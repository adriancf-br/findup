package br.com.findup.findup.service;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.dto.ResumoImovelCaixa;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.entity.PublicacaoCsv;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import br.com.findup.findup.repository.PublicacaoCsvRepository;
import br.com.findup.findup.service.CaixaCsvService.PublicacaoAtual;
import br.com.findup.findup.service.ComparadorCsv.EstadoCsv;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Compara os imóveis com estrela com a publicação diária recém-carregada.
 * Só compara publicações válidas: data de geração nova e total de imóveis de pelo menos
 * {@code findup.alertas.fracao-minima-publicacao} (90%) do total da última publicação válida.
 */
@Service
public class AlertaCsvService {

    private static final Logger log = LoggerFactory.getLogger(AlertaCsvService.class);

    private final CaixaCsvService caixaCsvService;
    private final FavoritoRepository favoritoRepository;
    private final ImovelSnapshotRepository snapshotRepository;
    private final PublicacaoCsvRepository publicacaoRepository;
    private final EventoImovelService eventoService;
    private final AlertasProperties propriedades;
    private final Clock relogio;

    public AlertaCsvService(CaixaCsvService caixaCsvService, FavoritoRepository favoritoRepository,
                            ImovelSnapshotRepository snapshotRepository, PublicacaoCsvRepository publicacaoRepository,
                            EventoImovelService eventoService, AlertasProperties propriedades, Clock relogio) {
        this.caixaCsvService = caixaCsvService;
        this.favoritoRepository = favoritoRepository;
        this.snapshotRepository = snapshotRepository;
        this.publicacaoRepository = publicacaoRepository;
        this.eventoService = eventoService;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @EventListener
    public void aoCarregarPublicacao(PublicacaoCsvCarregada evento) {
        try {
            compararPublicacaoAtual();
        } catch (Exception erro) {
            log.error("Falha ao comparar a publicação diária com os imóveis com estrela.", erro);
        }
    }

    /** @return true quando a publicação foi aceita e comparada */
    @Transactional
    public boolean compararPublicacaoAtual() throws IOException {
        PublicacaoAtual publicacao = caixaCsvService.obterPublicacaoAtual();
        if (publicacao.dataGeracao() == null) {
            log.warn("Publicação diária sem data de geração: comparação dos alertas ignorada.");
            return false;
        }
        if (publicacaoRepository.existsById(publicacao.dataGeracao())) {
            return false; // já vista (a sincronização recarrega o mesmo CSV a cada ciclo)
        }
        Optional<PublicacaoCsv> ultimaValida = publicacaoRepository.findFirstByValidaTrueOrderByDataGeracaoDesc();
        if (ultimaValida.isPresent() && !publicacao.dataGeracao().isAfter(ultimaValida.get().getDataGeracao())) {
            log.warn("Publicação de {} é mais antiga que a última válida ({}): não comparada.",
                    publicacao.dataGeracao(), ultimaValida.get().getDataGeracao());
            return false;
        }
        boolean valida = ultimaValida.isEmpty()
                || publicacao.totalImoveis() >= ultimaValida.get().getTotalImoveis() * propriedades.fracaoMinimaPublicacao();
        publicacaoRepository.save(new PublicacaoCsv(publicacao.dataGeracao(), publicacao.totalImoveis(), valida,
                OffsetDateTime.now(relogio)));
        if (!valida) {
            log.warn("Publicação de {} inválida para os alertas: {} imóveis, menos de {}% dos {} da publicação de {}.",
                    publicacao.dataGeracao(), publicacao.totalImoveis(),
                    Math.round(propriedades.fracaoMinimaPublicacao() * 100),
                    ultimaValida.get().getTotalImoveis(), ultimaValida.get().getDataGeracao());
            return false;
        }

        List<String> numeros = favoritoRepository.listarNumerosComEstrela();
        Map<String, ResumoImovelCaixa> resumos = caixaCsvService.buscarResumos(numeros);
        int eventos = 0;
        for (String numero : numeros) {
            eventos += observar(numero, resumos.get(numero), publicacao).size();
        }
        log.info("Publicação de {} comparada: {} imóveis com estrela, {} eventos novos.",
                publicacao.dataGeracao(), numeros.size(), eventos);
        return true;
    }

    /**
     * Grava o estado do CSV no snapshot assim que o imóvel ganha a primeira estrela,
     * para a próxima publicação já ter com o que comparar. Não gera evento.
     */
    @Transactional
    public void observarPrimeiraVez(String numero, ResumoImovelCaixa resumo) {
        if (resumo == null || snapshotRepository.findById(numero).map(s -> s.getOrigemCsvData() != null).orElse(false)) {
            return;
        }
        try {
            observar(numero, resumo, caixaCsvService.obterPublicacaoAtual());
        } catch (IOException erro) {
            log.warn("Não foi possível registrar o estado inicial do imóvel {}.", numero, erro);
        }
    }

    private List<?> observar(String numero, ResumoImovelCaixa resumo, PublicacaoAtual publicacao) {
        ImovelSnapshot snapshot = snapshotRepository.findById(numero).orElseGet(() -> new ImovelSnapshot(numero));
        EstadoCsv anterior = snapshot.getOrigemCsvData() == null ? null : estado(snapshot);
        if (resumo == null && anterior == null) {
            return List.of(); // nunca visto no CSV: nada a comparar nem a guardar
        }
        EstadoCsv atual = resumo != null
                ? new EstadoCsv(true, resumo.preco(), resumo.valorAvaliacao(), vazioComoNulo(resumo.modalidade()),
                vazioComoNulo(resumo.financiamento()), limitar(vazioComoNulo(resumo.endereco()), 500))
                : EstadoCsv.ausente(anterior);

        List<MudancaDetectada> mudancas = ComparadorCsv.comparar(numero, anterior, atual, publicacao.dataGeracao());
        snapshot.setNaPublicacao(atual.presente());
        snapshot.setPreco(atual.preco());
        snapshot.setValorAvaliacao(atual.valorAvaliacao());
        snapshot.setModalidade(atual.modalidade());
        snapshot.setFinanciamento(atual.financiamento());
        snapshot.setEndereco(atual.endereco());
        snapshot.setOrigemCsvData(publicacao.dataGeracao());
        snapshotRepository.save(snapshot);
        return eventoService.registrar(numero, mudancas);
    }

    private static EstadoCsv estado(ImovelSnapshot s) {
        return new EstadoCsv(!Boolean.FALSE.equals(s.getNaPublicacao()), s.getPreco(), s.getValorAvaliacao(),
                s.getModalidade(), s.getFinanciamento(), s.getEndereco());
    }

    private static String limitar(String texto, int tamanho) {
        return texto == null || texto.length() <= tamanho ? texto : texto.substring(0, tamanho);
    }

    private static String vazioComoNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
