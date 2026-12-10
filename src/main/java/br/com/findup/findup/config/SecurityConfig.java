package br.com.findup.findup.config;

import br.com.findup.findup.service.UsuarioDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            DaoAuthenticationProvider authenticationProvider)
            throws Exception {

        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(
                                CookieCsrfTokenRepository.withHttpOnlyFalse()
                        )
                        .ignoringRequestMatchers("/api/usuarios/cadastro")
                )
                .authenticationProvider(authenticationProvider)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/garimpo/**", "/api/favoritos/**", "/api/notificacoes/**").authenticated()
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/login",
                                "/login.html",
                                "/cadastro",
                                "/cadastro.html",
                                "/pesquisa",
                                "/pesquisa.html",
                                "/tempo-real",
                                "/tempo-real.html",
                                "/com-estrela",
                                "/com-estrela.html",
                                "/detalhes",
                                "/detalhes.html",
                                "/favoritos",
                                "/favoritos.html",
                                "/api/usuarios/cadastro",
                                "/api/usuario",
                                "/api/csrf",
                                "/css/**",
                                "/js/**"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/imoveis",
                                "/api/caixa/estados",
                                "/api/caixa/cidades",
                                "/api/caixa/indicadores",
                                "/api/caixa/imoveis"
                        ).permitAll()
                        .anyRequest().permitAll()
                )
                // Na API, visitante recebe 401 (e não o redirecionamento para a página de login).
                .exceptionHandling(erros -> erros.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                         .defaultSuccessUrl("/inicio", true)
                        .failureUrl("/login?erro=google")
                )
                .logout(logout -> logout
                        .logoutSuccessUrl("/login")
                        .permitAll()
                );

        return http.build();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            UsuarioDetailsService usuarioDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(usuarioDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
