package br.com.findup.findup.controller;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.config.SecurityConfig;
import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.entity.NivelAlerta;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelEventoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import br.com.findup.findup.service.AlertaCsvService;
import br.com.findup.findup.service.CaixaCsvService;
import br.com.findup.findup.service.FavoritoService;
import br.com.findup.findup.service.GarimpoService;
import br.com.findup.findup.service.UsuarioDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A lista "Com estrela" carrega só do banco e do CSV: com o site da Caixa fora do ar (toda leitura de anúncio
 * falha) e até com a publicação diária indisponível, GET /api/favoritos responde 200 com o último snapshot de
 * cada imóvel. Usa o {@link FavoritoService} real; só repositórios e serviços externos são dublês.
 */
@WebMvcTest(controllers = FavoritoController.class,
        properties = {
                "spring.security.oauth2.client.registration.google.client-id=teste",
                "spring.security.oauth2.client.registration.google.client-secret=teste"
        })
@Import({SecurityConfig.class, FavoritoService.class, ComEstrelaCaixaForaDoArTest.Configuracao.class})
class ComEstrelaCaixaForaDoArTest {

    private static final String EMAIL = "pessoa@exemplo.com";

    @TestConfiguration
    static class Configuracao {
        @Bean
        AlertasProperties alertasProperties() {
            return new AlertasProperties(1_800_000, 0, 40, 0, 3, 14_400_000, 5, 0.9);
        }
    }

    @Autowired private MockMvc mvc;

    @MockitoBean private FavoritoRepository favoritoRepository;
    @MockitoBean private ImovelSnapshotRepository snapshotRepository;
    @MockitoBean private ImovelEventoRepository eventoRepository;
    @MockitoBean private CaixaCsvService caixaCsvService;
    @MockitoBean private AlertaCsvService alertaCsvService;
    @MockitoBean private UsuarioDetailsService usuarioDetailsService;
    /** O site da Caixa: qualquer leitura de anúncio falha. */
    @MockitoBean private GarimpoService garimpoService;

    @BeforeEach
    void caixaForaDoAr() {
        lenient().when(garimpoService.lerAnuncioSemCache(anyString()))
                .thenThrow(new IllegalStateException("Caixa fora do ar (HTTP 503)"));
        lenient().when(garimpoService.investigar(any()))
                .thenThrow(new IllegalStateException("Caixa não respondeu (timeout)"));
    }

    private static Favorito estrela(String numero) {
        Favorito f = new Favorito();
        f.setEmailUsuario(EMAIL);
        f.setNumeroImovel(numero);
        f.setUf("PR");
        f.setCidade("LONDRINA");
        f.setBairro("CENTRO");
        f.setNivelAlerta(NivelAlerta.URGENTES);
        return f;
    }

    @Test
    void listaCarregaDoSnapshotComACaixaEOCsvFora() throws Exception {
        when(favoritoRepository.findByEmailUsuarioOrderByCriadoEmDesc(EMAIL))
                .thenReturn(List.of(estrela("111"), estrela("222"), estrela("333")));
        when(caixaCsvService.buscarResumos(any())).thenThrow(new IOException("CSV indisponível"));

        ImovelSnapshot lido = new ImovelSnapshot("111");
        lido.setSituacaoPagina("DISPONIVEL");
        lido.setDataEvento(LocalDateTime.of(2026, 12, 10, 18, 0));
        lido.setLances(2);
        lido.setUltimoLance(new BigDecimal("299263.09"));
        lido.setDespesas("CEF_QUITA");
        lido.setPaginaConsultadaEm(OffsetDateTime.of(2026, 12, 9, 23, 10, 0, 0, ZoneOffset.ofHours(-3)));
        ImovelSnapshot soDoCsv = new ImovelSnapshot("222"); // observado no CSV, anúncio ainda não lido
        when(snapshotRepository.findAllById(any())).thenReturn(List.of(lido, soDoCsv));
        when(eventoRepository.listarDosImoveis(any())).thenReturn(List.of());

        mvc.perform(get("/api/favoritos").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].numeroImovel").value("111"))
                .andExpect(jsonPath("$[0].situacao").value("DISPONIVEL"))
                .andExpect(jsonPath("$[0].dataEvento").value("2026-12-10T18:00"))
                .andExpect(jsonPath("$[0].lances").value(2))
                .andExpect(jsonPath("$[0].despesas").value("CEF_QUITA"))
                .andExpect(jsonPath("$[0].paginaConsultadaEm").isNotEmpty())
                // CSV fora: "na lista atual" fica desconhecido (nulo), e não "saiu da lista"
                .andExpect(jsonPath("$[0].naListaAtual").value(nullValue()))
                .andExpect(jsonPath("$[0].bairro").value("CENTRO"))
                // sem leitura do anúncio: a página mostra "Não consultado ainda"
                .andExpect(jsonPath("$[1].paginaConsultadaEm").value(nullValue()))
                .andExpect(jsonPath("$[1].situacao").value(nullValue()))
                .andExpect(jsonPath("$[2].paginaConsultadaEm").value(nullValue()));

        verifyNoInteractions(garimpoService);
    }
}
