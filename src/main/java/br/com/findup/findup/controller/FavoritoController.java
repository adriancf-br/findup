package br.com.findup.findup.controller;

import br.com.findup.findup.service.FavoritoService;
import br.com.findup.findup.service.FavoritoService.FavoritoDTO;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Favoritos ("Acompanhar") do usuário conectado. */
@RestController
@RequestMapping("/api/favoritos")
public class FavoritoController {

    private final FavoritoService favoritoService;

    public FavoritoController(FavoritoService favoritoService) {
        this.favoritoService = favoritoService;
    }

    @GetMapping
    public List<FavoritoDTO> listar(Authentication autenticacao) throws IOException {
        return favoritoService.listar(email(autenticacao));
    }

    @GetMapping("/numeros")
    public List<String> numeros(Authentication autenticacao) {
        return favoritoService.listarNumeros(email(autenticacao));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void adicionar(Authentication autenticacao, @RequestBody RequisicaoFavorito requisicao) throws IOException {
        try {
            favoritoService.adicionar(email(autenticacao), requisicao == null ? null : requisicao.numeroImovel());
        } catch (IllegalArgumentException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, erro.getMessage());
        }
    }

    @DeleteMapping("/{numeroImovel}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(Authentication autenticacao, @PathVariable String numeroImovel) {
        favoritoService.remover(email(autenticacao), numeroImovel);
    }

    /** Identifica o usuário pelo e-mail (login com Google ou com e-mail e senha). */
    private static String email(Authentication autenticacao) {
        if (autenticacao == null || !autenticacao.isAuthenticated()
                || "anonymousUser".equals(autenticacao.getPrincipal())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Entre para usar os favoritos.");
        }
        String email = autenticacao.getPrincipal() instanceof OidcUser usuario && usuario.getEmail() != null
                ? usuario.getEmail()
                : autenticacao.getName();
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public record RequisicaoFavorito(String numeroImovel) {}
}
