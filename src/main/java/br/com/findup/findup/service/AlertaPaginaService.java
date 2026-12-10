package br.com.findup.findup.service;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import br.com.findup.findup.service.AnuncioCaixaParser.DadosAnuncio;
import br.com.findup.findup.service.ComparadorPagina.EstadoPagina;
import br.com.findup.findup.service.GarimpoService.LeituraAnuncio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Consulta periódica dos anúncios dos imóveis com estrela (sino diferente de NENHUM).
 *
 * <p>Proteções para não sobrecarregar o site da Caixa: no máximo {@code max-por-ciclo} anúncios por ciclo,
 * pausa entre as requisições e, depois de {@code max-erros-seguidos} falhas seguidas (ex.: 403),
 * o ciclo é interrompido e o intervalo dobra até o teto. Nunca tenta contornar bloqueio ou captcha.
 * Falha de leitura nunca gera evento: fica para o próximo ciclo.</p>
 */
@Service
public class AlertaPaginaService {

    private static final Logger log = LoggerFactory.getLogger(AlertaPaginaService.class);

    private final GarimpoService garimpoService;
    private final FavoritoRepository favoritoRepository;
    private final ImovelSnapshotRepository snapshotRepository;
    private final EventoImovelService eventoService;
    private final AlertasProperties propriedades;
    private final Clock relogio;
    private final TransactionOperations transacao;

    /** Intervalo atual (dobra a cada ciclo interrompido) e quando o próximo ciclo pode rodar. */
    private Duration intervaloAtual;
    private Instant proximoCicloEm = Instant.MIN;

    public AlertaPaginaService(GarimpoService garimpoService, FavoritoRepository favoritoRepository,
                               ImovelSnapshotRepository snapshotRepository, EventoImovelService eventoService,
                               AlertasProperties propriedades, Clock relogio, TransactionOperations transacao) {
        this.garimpoService = garimpoService;
        this.favoritoRepository = favoritoRepository;
        this.snapshotRepository = snapshotRepository;
        this.eventoService = eventoService;
        this.propriedades = propriedades;
        this.relogio = relogio;
        this.transacao = transacao;
        this.intervaloAtual = Duration.ofMillis(propriedades.intervaloPaginaMs());
    }

    @Scheduled(initialDelayString = "${findup.alertas.atraso-inicial-pagina-ms:120000}",
            fixedDelayString = "${findup.alertas.intervalo-pagina-ms:1800000}")
    public void cicloAgendado() {
        try {
            executarCiclo();
        } catch (Exception erro) {
            log.error("Falha no ciclo de consulta dos anúncios com estrela.", erro);
        }
    }

    /** @return quantos anúncios foram lidos com sucesso neste ciclo */
    public synchronized int executarCiclo() {
        Instant agora = relogio.instant();
        if (agora.isBefore(proximoCicloEm)) {
            log.info("Consulta dos anúncios adiada até {} depois de erros seguidos.", proximoCicloEm);
            return 0;
        }

        List<String> fila = filaDoCiclo();
        int lidos = 0;
        int errosSeguidos = 0;
        for (int i = 0; i < fila.size(); i++) {
            if (i > 0) pausar(Duration.ofMillis(propriedades.pausaEntreRequisicoesMs()));
            String numero = fila.get(i);
            LeituraAnuncio leitura = garimpoService.lerAnuncioSemCache(numero);
            if (leitura.resultado() == LeituraAnuncio.Resultado.FALHA) {
                errosSeguidos++;
                log.warn("Anúncio do imóvel {} não lido ({}). Fica para o próximo ciclo.", numero, leitura.mensagem());
                if (errosSeguidos >= propriedades.maxErrosSeguidos()) {
                    recuar();
                    return lidos;
                }
                continue;
            }
            errosSeguidos = 0;
            processar(numero, leitura);
            lidos++;
        }
        intervaloAtual = Duration.ofMillis(propriedades.intervaloPaginaMs());
        proximoCicloEm = Instant.MIN;
        return lidos;
    }

    /** Grava o novo estado e as mudanças de uma leitura bem-sucedida. */
    void processar(String numero, LeituraAnuncio leitura) {
        transacao.executeWithoutResult(status -> {
            ImovelSnapshot snapshot = snapshotRepository.findById(numero).orElseGet(() -> new ImovelSnapshot(numero));
            EstadoPagina anterior = snapshot.getPaginaConsultadaEm() == null ? null : estado(snapshot);
            LocalDateTime agora = LocalDateTime.now(relogio);
            ComparadorPagina.Resultado resultado = ComparadorPagina.comparar(numero, anterior, estado(leitura), agora);

            EstadoPagina novo = resultado.estado();
            snapshot.setSituacaoPagina(novo.situacao());
            snapshot.setDataEvento(novo.dataEvento());
            snapshot.setMarcoPrazo(novo.marcoPrazo());
            snapshot.setLances(novo.lances());
            snapshot.setUltimoLance(novo.ultimoLance());
            snapshot.setDespesas(novo.despesas());
            snapshot.setPaginaConsultadaEm(OffsetDateTime.now(relogio));
            snapshotRepository.save(snapshot);
            eventoService.registrar(numero, resultado.mudancas());
        });
    }

    /**
     * Imóveis a consultar: primeiro os com prazo mais próximo (Venda Online e leilões), depois os demais,
     * e por último os que nunca tiveram prazo; limitado a max-por-ciclo.
     */
    List<String> filaDoCiclo() {
        List<String> numeros = favoritoRepository.listarNumerosComAlerta();
        Map<String, ImovelSnapshot> snapshots = snapshotRepository.findAllById(numeros).stream()
                .collect(Collectors.toMap(ImovelSnapshot::getNumeroImovel, Function.identity()));
        LocalDateTime agora = LocalDateTime.now(relogio);
        Comparator<String> porPrazo = Comparator.comparing(numero -> {
            ImovelSnapshot s = snapshots.get(numero);
            LocalDateTime prazo = s == null ? null : s.getDataEvento();
            return prazo == null || prazo.isBefore(agora) ? LocalDateTime.MAX : prazo;
        });
        return numeros.stream().sorted(porPrazo).limit(Math.max(0, propriedades.maxPorCiclo())).toList();
    }

    private void recuar() {
        Duration teto = Duration.ofMillis(propriedades.tetoIntervaloMs());
        intervaloAtual = intervaloAtual.multipliedBy(2).compareTo(teto) > 0 ? teto : intervaloAtual.multipliedBy(2);
        proximoCicloEm = relogio.instant().plus(intervaloAtual);
        log.warn("{} erros seguidos ao ler anúncios da Caixa: ciclo interrompido; próximo a partir de {}.",
                propriedades.maxErrosSeguidos(), proximoCicloEm);
    }

    /** Pausa entre requisições. Protegido para os testes não esperarem. */
    protected void pausar(Duration duracao) {
        if (duracao.isZero() || duracao.isNegative()) return;
        try {
            Thread.sleep(duracao);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        }
    }

    Instant proximoCicloEm() {
        return proximoCicloEm;
    }

    static EstadoPagina estado(LeituraAnuncio leitura) {
        if (leitura.resultado() == LeituraAnuncio.Resultado.RETIRADO) {
            return new EstadoPagina(ComparadorPagina.RETIRADO, null, null, null, null, null);
        }
        DadosAnuncio dados = leitura.dados();
        String despesas = AnuncioCaixaParser.DESPESAS_NAO_IDENTIFICADA.equals(dados.despesas()) ? null : dados.despesas();
        return new EstadoPagina(dados.encerrada() ? ComparadorPagina.ENCERRADA : ComparadorPagina.DISPONIVEL,
                dados.dataEncerramento(), null, leitura.lances().quantidade(), leitura.lances().ultimo(), despesas);
    }

    private static EstadoPagina estado(ImovelSnapshot s) {
        return new EstadoPagina(s.getSituacaoPagina(), s.getDataEvento(), s.getMarcoPrazo(), s.getLances(),
                s.getUltimoLance(), s.getDespesas());
    }
}
