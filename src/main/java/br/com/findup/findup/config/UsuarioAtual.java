package br.com.findup.findup.config;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Optional;

/**
 * Usuário conectado, identificado pelo e-mail em minúsculas: login com Google (OidcUser, que não precisa
 * estar na tabela usuarios) ou com e-mail e senha (o nome do usuário já é o e-mail).
 */
public final class UsuarioAtual {

    private UsuarioAtual() {
    }

    /** E-mail do usuário conectado; vazio para visitante. */
    public static Optional<String> email() {
        return email(SecurityContextHolder.getContext().getAuthentication());
    }

    public static Optional<String> email(Authentication autenticacao) {
        if (autenticacao == null || !autenticacao.isAuthenticated()
                || autenticacao instanceof AnonymousAuthenticationToken
                || "anonymousUser".equals(autenticacao.getPrincipal())) {
            return Optional.empty();
        }
        String email = autenticacao.getPrincipal() instanceof OidcUser usuario && usuario.getEmail() != null
                ? usuario.getEmail()
                : autenticacao.getName();
        return email == null || email.isBlank() ? Optional.empty() : Optional.of(email.trim().toLowerCase(Locale.ROOT));
    }

    /** E-mail do usuário conectado ou 401 para visitante. */
    public static String exigirEmail() {
        return email().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Entre na sua conta para usar a estrela e os alertas."));
    }
}
