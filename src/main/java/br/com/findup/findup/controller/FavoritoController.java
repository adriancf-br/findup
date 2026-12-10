package br.com.findup.findup.controller;

import br.com.findup.findup.config.UsuarioAtual;
import br.com.findup.findup.dto.EventoImovelDTO;
import br.com.findup.findup.entity.NivelAlerta;
import br.com.findup.findup.service.FavoritoService;
import br.com.findup.findup.service.FavoritoService.EstrelaNaoEncontradaException;
import br.com.findup.findup.service.FavoritoService.FavoritoDTO;
import br.com.findup.findup.service.FavoritoService.LimiteExcedidoException;
import br.com.findup.findup.service.FavoritoService.Limites;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Imóveis com estrela do usuário conectado e o nível de alerta ("sino") de cada um.
 * Na API e no banco o nome continua "favorito".
 */
@RestController
@RequestMapping("/api/favoritos")
public class FavoritoController {

    private final FavoritoService favoritoService;

    public FavoritoController(FavoritoService favoritoService) {
        this.favoritoService = favoritoService;
    }

    @GetMapping
    public List<FavoritoDTO> listar() throws IOException {
        return favoritoService.listar(UsuarioAtual.exigirEmail());
    }

    @GetMapping("/numeros")
    public List<String> numeros() {
        return favoritoService.listarNumeros(UsuarioAtual.exigirEmail());
    }

    /** Limites do plano grátis: estrelas e imóveis em "Todas as mudanças" (com quantos já estão em uso). */
    @GetMapping("/limites")
    public Limites limites() {
        return favoritoService.limites(UsuarioAtual.exigirEmail());
    }

    /** Marca a estrela. Corpo: {"numeroImovel": "...", "nivelAlerta": "TODAS"}; sem nível, "Só urgentes". */
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void adicionar(@RequestBody RequisicaoFavorito requisicao) throws IOException {
        String email = UsuarioAtual.exigirEmail();
        executar(() -> favoritoService.adicionar(email, requisicao == null ? null : requisicao.numeroImovel(),
                requisicao == null ? null : requisicao.nivelAlerta()));
    }

    /** Mesmo efeito do POST, com o número na URL e corpo opcional {"nivelAlerta": ...}. */
    @PutMapping("/{numeroImovel}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marcar(@PathVariable String numeroImovel,
                       @RequestBody(required = false) RequisicaoNivel requisicao) throws IOException {
        String email = UsuarioAtual.exigirEmail();
        executar(() -> favoritoService.adicionar(email, numeroImovel, requisicao == null ? null : requisicao.nivelAlerta()));
    }

    @PatchMapping("/{numeroImovel}")
    public Map<String, String> alterarNivel(@PathVariable String numeroImovel,
                                            @RequestBody RequisicaoNivel requisicao) throws IOException {
        String email = UsuarioAtual.exigirEmail();
        NivelAlerta[] nivel = new NivelAlerta[1];
        executar(() -> nivel[0] = favoritoService.alterarNivel(email, numeroImovel,
                requisicao == null ? null : requisicao.nivelAlerta()));
        return Map.of("nivelAlerta", nivel[0].name());
    }

    @DeleteMapping("/{numeroImovel}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable String numeroImovel) {
        favoritoService.remover(UsuarioAtual.exigirEmail(), numeroImovel);
    }

    @GetMapping("/{numeroImovel}/historico")
    public List<EventoImovelDTO> historico(@PathVariable String numeroImovel) throws IOException {
        String email = UsuarioAtual.exigirEmail();
        List<EventoImovelDTO>[] eventos = new List[1];
        executar(() -> eventos[0] = favoritoService.historico(email, numeroImovel));
        return eventos[0];
    }

    /** Traduz as regras do serviço em respostas HTTP (corpo no formato ProblemDetail). */
    private static void executar(Acao acao) throws IOException {
        try {
            acao.executar();
        } catch (LimiteExcedidoException erro) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, erro.getMessage());
        } catch (EstrelaNaoEncontradaException erro) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, erro.getMessage());
        } catch (IllegalArgumentException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, erro.getMessage());
        }
    }

    @FunctionalInterface
    private interface Acao {
        void executar() throws IOException;
    }

    public record RequisicaoFavorito(String numeroImovel, NivelAlerta nivelAlerta) {}

    public record RequisicaoNivel(NivelAlerta nivelAlerta) {}
}
