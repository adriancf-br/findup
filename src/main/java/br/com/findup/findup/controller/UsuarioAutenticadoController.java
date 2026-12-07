package br.com.findup.findup.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.web.csrf.CsrfToken;

import java.util.Map;

@RestController
public class UsuarioAutenticadoController {

    @GetMapping("/api/csrf")
    public Map<String, String> obterTokenCsrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }

    @GetMapping("/api/usuario")
    public Map<String, Object> usuario() {

        Authentication autenticacao =
                SecurityContextHolder.getContext().getAuthentication();

        if (autenticacao == null
                || !autenticacao.isAuthenticated()
                || autenticacao.getPrincipal().equals("anonymousUser")) {

            return Map.of("autenticado", false);
        }

        Object principal = autenticacao.getPrincipal();

        if (principal instanceof OidcUser usuario) {
            return Map.of(
                    "autenticado", true,
                    "nome", usuario.getFullName(),
                    "email", usuario.getEmail(),
                    "foto", usuario.getUserInfo().getPicture()
            );
        }

        return Map.of(
                "autenticado", true,
                "nome", autenticacao.getName(),
                "email", autenticacao.getName()
        );
    }
}