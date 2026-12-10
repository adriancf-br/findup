package br.com.findup.findup.controller;

import br.com.findup.findup.config.SecurityConfig;
import br.com.findup.findup.entity.NivelAlerta;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.service.FavoritoService;
import br.com.findup.findup.service.FavoritoService.LimiteExcedidoException;
import br.com.findup.findup.service.NotificacaoService;
import br.com.findup.findup.service.UsuarioDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API da estrela e das notificações com a configuração de segurança real (MockMvc, sem banco). */
@WebMvcTest(controllers = {FavoritoController.class, NotificacaoController.class},
        properties = {
                "spring.security.oauth2.client.registration.google.client-id=teste",
                "spring.security.oauth2.client.registration.google.client-secret=teste",
                "spring.mvc.problemdetails.enabled=true"
        })
@Import(SecurityConfig.class)
class AlertasApiTest {

    private static final String EMAIL = "pessoa@exemplo.com";

    @Autowired private MockMvc mvc;

    @MockitoBean private FavoritoService favoritoService;
    @MockitoBean private NotificacaoService notificacaoService;
    @MockitoBean private FavoritoRepository favoritoRepository;
    @MockitoBean private UsuarioDetailsService usuarioDetailsService;

    @Test
    void visitanteRecebe401NosEndpointsDeEstrelaQueJaExistiam() throws Exception {
        mvc.perform(get("/api/favoritos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/favoritos/numeros")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/favoritos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"numeroImovel\":\"123\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void visitanteRecebe401NosNovosEndpoints() throws Exception {
        mvc.perform(put("/api/favoritos/123").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/favoritos/123").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nivelAlerta\":\"TODAS\"}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/favoritos/123/historico")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notificacoes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notificacoes/nao-lidas/total")).andExpect(status().isUnauthorized());
    }

    @Test
    void passarDoLimiteDeTodasDa409ComMensagem() throws Exception {
        when(favoritoService.alterarNivel(EMAIL, "123", NivelAlerta.TODAS))
                .thenThrow(new LimiteExcedidoException("No plano grátis, até 5 imóveis podem avisar sobre todas as mudanças."));

        mvc.perform(patch("/api/favoritos/123").with(user(EMAIL)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nivelAlerta\":\"TODAS\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No plano grátis, até 5 imóveis podem avisar sobre todas as mudanças."));
    }

    @Test
    void alterarNivelDevolveONovoNivel() throws Exception {
        when(favoritoService.alterarNivel(EMAIL, "123", NivelAlerta.NENHUM)).thenReturn(NivelAlerta.NENHUM);

        mvc.perform(patch("/api/favoritos/123").with(user(EMAIL)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nivelAlerta\":\"NENHUM\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivelAlerta").value("NENHUM"));
    }

    @Test
    void marcarEstrelaSemCorpoUsaONivelPadrao() throws Exception {
        mvc.perform(put("/api/favoritos/123").with(user(EMAIL)).with(csrf())).andExpect(status().isNoContent());

        verify(favoritoService).adicionar(org.mockito.ArgumentMatchers.eq(EMAIL),
                org.mockito.ArgumentMatchers.eq("123"), isNull());
    }

    @Test
    void marcarTodasComoLidas() throws Exception {
        when(notificacaoService.marcarLidas(EMAIL, null, true)).thenReturn(4);

        mvc.perform(post("/api/notificacoes/lidas").with(user(EMAIL)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"todas\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marcadas").value(4));
    }

    @Test
    void marcarAlgumasComoLidas() throws Exception {
        when(notificacaoService.marcarLidas(EMAIL, java.util.List.of(1L, 2L), false)).thenReturn(2);

        mvc.perform(post("/api/notificacoes/lidas").with(user(EMAIL)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marcadas").value(2));
    }

    @Test
    void totalDeNaoLidas() throws Exception {
        when(notificacaoService.contarNaoLidas(EMAIL)).thenReturn(3L);

        mvc.perform(get("/api/notificacoes/nao-lidas/total").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
    }
}
