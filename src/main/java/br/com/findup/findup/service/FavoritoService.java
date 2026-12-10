package br.com.findup.findup.service;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.dto.EventoImovelDTO;
import br.com.findup.findup.dto.ResumoImovelCaixa;
import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.entity.ImovelEvento;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.entity.NivelAlerta;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelEventoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Imóveis com estrela (na API e no banco, "favoritos") e o nível de alerta de cada um. */
@Service
public class FavoritoService {

    private static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");

    private final FavoritoRepository repository;
    private final CaixaCsvService caixaCsvService;
    private final ImovelSnapshotRepository snapshotRepository;
    private final ImovelEventoRepository eventoRepository;
    private final AlertaCsvService alertaCsvService;
    /** Quantos imóveis cada usuário pode marcar com estrela (findup.estrela.limite). */
    private final int limitePorUsuario;
    /** Quantos imóveis cada usuário pode deixar em "Todas as mudanças" (findup.alertas.limite-todas). */
    private final int limiteTodas;

    public FavoritoService(FavoritoRepository repository, CaixaCsvService caixaCsvService,
                           ImovelSnapshotRepository snapshotRepository, ImovelEventoRepository eventoRepository,
                           AlertaCsvService alertaCsvService, AlertasProperties alertas,
                           @Value("${findup.estrela.limite:10}") int limitePorUsuario) {
        this.repository = repository;
        this.caixaCsvService = caixaCsvService;
        this.snapshotRepository = snapshotRepository;
        this.eventoRepository = eventoRepository;
        this.alertaCsvService = alertaCsvService;
        this.limitePorUsuario = limitePorUsuario;
        this.limiteTodas = alertas.limiteTodas();
    }

    /** Pedido acima de um limite do plano grátis (vira HTTP 409). */
    public static class LimiteExcedidoException extends RuntimeException {
        public LimiteExcedidoException(String mensagem) {
            super(mensagem);
        }
    }

    /** Imóvel sem estrela deste usuário (vira HTTP 404). */
    public static class EstrelaNaoEncontradaException extends RuntimeException {
        public EstrelaNaoEncontradaException(String mensagem) {
            super(mensagem);
        }
    }

    public record Limites(int estrelas, int todas, long usadasTodas) {}

    public Limites limites(String email) {
        return new Limites(limitePorUsuario, limiteTodas,
                repository.countByEmailUsuarioAndNivelAlerta(email, NivelAlerta.TODAS));
    }

    public List<String> listarNumeros(String email) {
        return repository.findByEmailUsuarioOrderByCriadoEmDesc(email).stream()
                .map(Favorito::getNumeroImovel)
                .toList();
    }

    /** Imóveis com estrela do usuário com os dados atuais da lista da Caixa, situação, nível e última novidade. */
    public List<FavoritoDTO> listar(String email) throws IOException {
        List<Favorito> favoritos = repository.findByEmailUsuarioOrderByCriadoEmDesc(email);
        List<String> numeros = favoritos.stream().map(Favorito::getNumeroImovel).toList();
        Map<String, ResumoImovelCaixa> atuais = caixaCsvService.buscarResumos(numeros);
        Map<String, ImovelSnapshot> snapshots = numeros.isEmpty() ? Map.of()
                : snapshotRepository.findAllById(numeros).stream()
                .collect(Collectors.toMap(ImovelSnapshot::getNumeroImovel, Function.identity()));
        Map<String, List<ImovelEvento>> eventos = numeros.isEmpty() ? Map.of()
                : eventoRepository.listarDosImoveis(numeros).stream()
                .collect(Collectors.groupingBy(ImovelEvento::getNumeroImovel, LinkedHashMap::new, Collectors.toList()));

        return favoritos.stream().map(f -> {
            ResumoImovelCaixa atual = atuais.get(f.getNumeroImovel());
            ImovelSnapshot snapshot = snapshots.get(f.getNumeroImovel());
            List<ImovelEvento> doImovel = eventos.getOrDefault(f.getNumeroImovel(), List.of());
            return new FavoritoDTO(
                    f.getNumeroImovel(),
                    atual != null ? atual.uf() : f.getUf(),
                    atual != null ? atual.cidade() : f.getCidade(),
                    atual != null ? atual.bairro() : f.getBairro(),
                    atual != null ? atual.endereco() : null,
                    atual != null ? atual.tipoImovel() : null,
                    atual != null ? atual.linkAcesso() : null,
                    atual != null ? atual.preco() : null,
                    atual != null ? atual.valorAvaliacao() : null,
                    atual != null ? atual.desconto() : null,
                    atual != null ? atual.modalidade() : null,
                    f.getPrecoAoFavoritar(),
                    f.getModalidadeAoFavoritar(),
                    atual != null,
                    f.getCriadoEm() == null ? null : f.getCriadoEm().toString(),
                    f.getNivelAlerta().name(),
                    snapshot == null ? null : snapshot.getSituacaoPagina(),
                    snapshot == null || snapshot.getDataEvento() == null ? null : snapshot.getDataEvento().toString(),
                    snapshot == null || snapshot.getPaginaConsultadaEm() == null ? null
                            : snapshot.getPaginaConsultadaEm().toString(),
                    doImovel.isEmpty() ? null : EventoImovelDTO.de(doImovel.getFirst()),
                    doImovel.size());
        }).toList();
    }

    /** Marca a estrela. Se já existe e um nível foi informado, só ajusta o nível. */
    public void adicionar(String email, String numeroImovel) throws IOException {
        adicionar(email, numeroImovel, null);
    }

    public void adicionar(String email, String numeroImovel, NivelAlerta nivel) throws IOException {
        String numero = normalizar(numeroImovel);
        if (numero.isBlank()) throw new IllegalArgumentException("Número do imóvel inválido.");
        if (repository.findByEmailUsuarioAndNumeroImovel(email, numero).isPresent()) {
            if (nivel != null) alterarNivel(email, numero, nivel);
            return;
        }
        if (repository.countByEmailUsuario(email) >= limitePorUsuario) {
            throw new IllegalArgumentException("Você já tem " + limitePorUsuario
                    + " imóveis com estrela. Tire a estrela de algum para marcar outro.");
        }
        NivelAlerta nivelInicial = nivel == null ? NivelAlerta.URGENTES : nivel;
        if (nivelInicial == NivelAlerta.TODAS) verificarLimiteTodas(email);
        ResumoImovelCaixa resumo = caixaCsvService.buscarResumos(List.of(numero)).get(numero);
        if (resumo == null) throw new IllegalArgumentException("Imóvel não encontrado na lista atual da Caixa.");

        Favorito favorito = new Favorito();
        favorito.setEmailUsuario(email);
        favorito.setNumeroImovel(numero);
        favorito.setUf(resumo.uf());
        favorito.setCidade(resumo.cidade());
        favorito.setBairro(resumo.bairro());
        favorito.setPrecoAoFavoritar(resumo.preco());
        favorito.setModalidadeAoFavoritar(resumo.modalidade());
        favorito.setNivelAlerta(nivelInicial);
        favorito.setCriadoEm(OffsetDateTime.now(FUSO_BRASILIA));
        try {
            repository.save(favorito);
        } catch (DataIntegrityViolationException duplicado) {
            return; // outro clique já gravou a mesma estrela
        }
        // Primeira observação: guarda o estado do CSV para a próxima publicação ter com o que comparar.
        alertaCsvService.observarPrimeiraVez(numero, resumo);
    }

    @Transactional
    public NivelAlerta alterarNivel(String email, String numeroImovel, NivelAlerta nivel) {
        if (nivel == null) throw new IllegalArgumentException("Informe o nível de alerta: TODAS, URGENTES ou NENHUM.");
        Favorito favorito = repository.findByEmailUsuarioAndNumeroImovel(email, normalizar(numeroImovel))
                .orElseThrow(() -> new EstrelaNaoEncontradaException("Este imóvel não está com estrela."));
        if (favorito.getNivelAlerta() == nivel) return nivel;
        if (nivel == NivelAlerta.TODAS) verificarLimiteTodas(email);
        favorito.setNivelAlerta(nivel);
        repository.save(favorito);
        return nivel;
    }

    public void remover(String email, String numeroImovel) {
        repository.deleteByEmailUsuarioAndNumeroImovel(email, normalizar(numeroImovel));
    }

    /** Histórico do imóvel (do mais novo para o mais antigo); só para quem tem estrela nele. */
    public List<EventoImovelDTO> historico(String email, String numeroImovel) {
        String numero = normalizar(numeroImovel);
        if (repository.findByEmailUsuarioAndNumeroImovel(email, numero).isEmpty()) {
            throw new EstrelaNaoEncontradaException("Este imóvel não está com estrela.");
        }
        return eventoRepository.findByNumeroImovelOrderByDetectadoEmDescIdDesc(numero).stream()
                .map(EventoImovelDTO::de)
                .toList();
    }

    private void verificarLimiteTodas(String email) {
        if (repository.countByEmailUsuarioAndNivelAlerta(email, NivelAlerta.TODAS) >= limiteTodas) {
            throw new LimiteExcedidoException("No plano grátis, até " + limiteTodas
                    + " imóveis podem avisar sobre todas as mudanças. Troque algum para \"Só urgentes\" e tente de novo.");
        }
    }

    private static String normalizar(String numero) {
        return numero == null ? "" : numero.replaceAll("\\D", "");
    }

    public record FavoritoDTO(
            String numeroImovel,
            String uf,
            String cidade,
            String bairro,
            String endereco,
            String tipoImovel,
            String linkAcesso,
            BigDecimal precoAtual,
            BigDecimal valorAvaliacao,
            BigDecimal desconto,
            String modalidadeAtual,
            BigDecimal precoAoFavoritar,
            String modalidadeAoFavoritar,
            boolean naListaAtual,
            String criadoEm,
            String nivelAlerta,
            String situacao,
            String dataEvento,
            String paginaConsultadaEm,
            EventoImovelDTO ultimoEvento,
            int totalEventos
    ) {}
}
