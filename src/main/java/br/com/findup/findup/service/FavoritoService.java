package br.com.findup.findup.service;

import br.com.findup.findup.dto.ResumoImovelCaixa;
import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.repository.FavoritoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
public class FavoritoService {

    private static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");

    private final FavoritoRepository repository;
    private final CaixaCsvService caixaCsvService;
    /** Quantos imóveis cada usuário pode marcar com estrela (findup.estrela.limite). */
    private final int limitePorUsuario;

    public FavoritoService(FavoritoRepository repository, CaixaCsvService caixaCsvService,
                           @Value("${findup.estrela.limite:10}") int limitePorUsuario) {
        this.repository = repository;
        this.caixaCsvService = caixaCsvService;
        this.limitePorUsuario = limitePorUsuario;
    }

    public List<String> listarNumeros(String email) {
        return repository.findByEmailUsuarioOrderByCriadoEmDesc(email).stream()
                .map(Favorito::getNumeroImovel)
                .toList();
    }

    /** Favoritos do usuário com os dados atuais da lista da Caixa. */
    public List<FavoritoDTO> listar(String email) throws IOException {
        List<Favorito> favoritos = repository.findByEmailUsuarioOrderByCriadoEmDesc(email);
        Map<String, ResumoImovelCaixa> atuais = caixaCsvService.buscarResumos(
                favoritos.stream().map(Favorito::getNumeroImovel).toList());
        return favoritos.stream().map(f -> {
            ResumoImovelCaixa atual = atuais.get(f.getNumeroImovel());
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
                    f.getCriadoEm() == null ? null : f.getCriadoEm().toString());
        }).toList();
    }

    public void adicionar(String email, String numeroImovel) throws IOException {
        String numero = normalizar(numeroImovel);
        if (numero.isBlank()) throw new IllegalArgumentException("Número do imóvel inválido.");
        if (repository.findByEmailUsuarioAndNumeroImovel(email, numero).isPresent()) return;
        if (repository.countByEmailUsuario(email) >= limitePorUsuario) {
            throw new IllegalArgumentException("Você já tem " + limitePorUsuario
                    + " imóveis com estrela. Tire a estrela de algum para marcar outro.");
        }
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
        favorito.setCriadoEm(OffsetDateTime.now(FUSO_BRASILIA));
        try {
            repository.save(favorito);
        } catch (DataIntegrityViolationException duplicado) {
            // Outro clique já gravou o mesmo favorito.
        }
    }

    public void remover(String email, String numeroImovel) {
        repository.deleteByEmailUsuarioAndNumeroImovel(email, normalizar(numeroImovel));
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
            String criadoEm
    ) {}
}
