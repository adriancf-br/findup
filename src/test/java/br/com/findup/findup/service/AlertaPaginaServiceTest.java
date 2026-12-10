package br.com.findup.findup.service;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.entity.TipoEvento;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import br.com.findup.findup.service.AnuncioCaixaParser.DadosAnuncio;
import br.com.findup.findup.service.AnuncioCaixaParser.Lances;
import br.com.findup.findup.service.GarimpoService.LeituraAnuncio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ciclo de consulta dos anúncios: falha nunca vira evento; erros seguidos interrompem e recuam. */
@ExtendWith(MockitoExtension.class)
class AlertaPaginaServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), FUSO);

    @Mock private GarimpoService garimpoService;
    @Mock private FavoritoRepository favoritoRepository;
    @Mock private ImovelSnapshotRepository snapshotRepository;
    @Mock private EventoImovelService eventoService;

    private AlertaPaginaService servico() {
        AlertasProperties propriedades = new AlertasProperties(1_800_000, 0, 40, 0, 3, 14_400_000, 5, 0.9);
        return new AlertaPaginaService(garimpoService, favoritoRepository, snapshotRepository, eventoService,
                propriedades, RELOGIO, TransactionOperations.withoutTransaction());
    }

    private static LeituraAnuncio lido(int lances) {
        DadosAnuncio dados = new DadosAnuncio(true, false, "Venda Online", null,
                LocalDateTime.now(RELOGIO).plusDays(5), false, null, new BigDecimal("150000.00"), null,
                true, true, "CEF_QUITA", "", "", "RESIDENCIAL", false, null, false);
        return new LeituraAnuncio(LeituraAnuncio.Resultado.LIDO, "https://venda-imoveis.caixa.gov.br/x", dados,
                new Lances(lances, lances == 0 ? null : new BigDecimal("155000.00")), "");
    }

    @Test
    void falhaDeConsultaNaoGeraEventoNemAlteraSnapshot() {
        when(favoritoRepository.listarNumerosComAlerta()).thenReturn(List.of("1"));
        when(garimpoService.lerAnuncioSemCache("1"))
                .thenReturn(LeituraAnuncio.falha("", "A Caixa respondeu com HTTP 403."));

        assertThat(servico().executarCiclo()).isZero();

        verify(eventoService, never()).registrar(anyString(), anyList());
        verify(snapshotRepository, never()).save(any());
    }

    @Test
    void tresErrosSeguidosInterrompemOCicloEAdiamOProximo() {
        when(favoritoRepository.listarNumerosComAlerta()).thenReturn(List.of("1", "2", "3", "4", "5"));
        when(garimpoService.lerAnuncioSemCache(anyString())).thenReturn(LeituraAnuncio.falha("", "HTTP 403"));
        AlertaPaginaService servico = servico();

        servico.executarCiclo();

        verify(garimpoService, times(3)).lerAnuncioSemCache(anyString());
        assertThat(servico.proximoCicloEm()).isEqualTo(RELOGIO.instant().plus(Duration.ofHours(1)));

        servico.executarCiclo(); // ainda no recuo: nem consulta
        verify(garimpoService, times(3)).lerAnuncioSemCache(anyString());
    }

    @Test
    void lanceNovoNaPaginaGeraDisputa() {
        ImovelSnapshot snapshot = new ImovelSnapshot("1");
        snapshot.setSituacaoPagina(ComparadorPagina.DISPONIVEL);
        snapshot.setDataEvento(LocalDateTime.now(RELOGIO).plusDays(5));
        snapshot.setLances(0);
        snapshot.setPaginaConsultadaEm(OffsetDateTime.now(RELOGIO).minusMinutes(30));
        when(favoritoRepository.listarNumerosComAlerta()).thenReturn(List.of("1"));
        when(snapshotRepository.findById("1")).thenReturn(Optional.of(snapshot));
        when(garimpoService.lerAnuncioSemCache("1")).thenReturn(lido(2));

        assertThat(servico().executarCiclo()).isEqualTo(1);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MudancaDetectada>> mudancas = ArgumentCaptor.forClass(List.class);
        verify(eventoService).registrar(eq("1"), mudancas.capture());
        assertThat(mudancas.getValue()).extracting(MudancaDetectada::tipo).containsExactly(TipoEvento.DISPUTA);
        assertThat(snapshot.getLances()).isEqualTo(2);
    }

    @Test
    void filaPriorizaPrazoMaisProximoERespeitaOMaximo() {
        ImovelSnapshot longe = new ImovelSnapshot("A");
        longe.setDataEvento(LocalDateTime.now(RELOGIO).plusDays(10));
        ImovelSnapshot perto = new ImovelSnapshot("B");
        perto.setDataEvento(LocalDateTime.now(RELOGIO).plusHours(3));
        when(favoritoRepository.listarNumerosComAlerta()).thenReturn(List.of("A", "C", "B"));
        when(snapshotRepository.findAllById(List.of("A", "C", "B"))).thenReturn(List.of(longe, perto));

        assertThat(servico().filaDoCiclo()).containsExactly("B", "A", "C");
    }
}
