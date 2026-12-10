package br.com.findup.findup.service;

import br.com.findup.findup.config.AlertasProperties;
import br.com.findup.findup.dto.ResumoImovelCaixa;
import br.com.findup.findup.entity.ImovelSnapshot;
import br.com.findup.findup.entity.PublicacaoCsv;
import br.com.findup.findup.entity.TipoEvento;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.ImovelSnapshotRepository;
import br.com.findup.findup.repository.PublicacaoCsvRepository;
import br.com.findup.findup.service.CaixaCsvService.PublicacaoAtual;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Validação da publicação diária antes de comparar (regra dos 90%). */
@ExtendWith(MockitoExtension.class)
class AlertaCsvServiceTest {

    private static final String NUMERO = "8787710707197";
    private static final LocalDate ONTEM = LocalDate.of(2026, 12, 8);
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 9);

    @Mock private CaixaCsvService caixaCsvService;
    @Mock private FavoritoRepository favoritoRepository;
    @Mock private ImovelSnapshotRepository snapshotRepository;
    @Mock private PublicacaoCsvRepository publicacaoRepository;
    @Mock private EventoImovelService eventoService;

    private AlertaCsvService servico() {
        AlertasProperties propriedades = new AlertasProperties(1_800_000, 0, 40, 0, 3, 14_400_000, 5, 0.9);
        Clock relogio = Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        return new AlertaCsvService(caixaCsvService, favoritoRepository, snapshotRepository, publicacaoRepository,
                eventoService, propriedades, relogio);
    }

    private void ultimaValidaCom(int total) {
        when(publicacaoRepository.existsById(HOJE)).thenReturn(false);
        when(publicacaoRepository.findFirstByValidaTrueOrderByDataGeracaoDesc())
                .thenReturn(Optional.of(new PublicacaoCsv(ONTEM, total, true, OffsetDateTime.now())));
    }

    private static ImovelSnapshot snapshotNaPublicacao() {
        ImovelSnapshot s = new ImovelSnapshot(NUMERO);
        s.setNaPublicacao(true);
        s.setPreco(new BigDecimal("150000.00"));
        s.setModalidade("Venda Online");
        s.setOrigemCsvData(ONTEM);
        return s;
    }

    @Test
    void publicacaoComMenosDe90PorCentoNaoEComparadaENaoGeraEncerrada() throws Exception {
        ultimaValidaCom(1000);
        when(caixaCsvService.obterPublicacaoAtual()).thenReturn(new PublicacaoAtual(HOJE, 800));

        assertThat(servico().compararPublicacaoAtual()).isFalse();

        ArgumentCaptor<PublicacaoCsv> salva = ArgumentCaptor.forClass(PublicacaoCsv.class);
        verify(publicacaoRepository).save(salva.capture());
        assertThat(salva.getValue().isValida()).isFalse();
        verify(caixaCsvService, never()).buscarResumos(any());
        verify(eventoService, never()).registrar(anyString(), anyList());
        verify(snapshotRepository, never()).save(any());
    }

    @Test
    void publicacaoValidaComImovelAusenteGeraEncerrada() throws Exception {
        ultimaValidaCom(1000);
        when(caixaCsvService.obterPublicacaoAtual()).thenReturn(new PublicacaoAtual(HOJE, 950));
        when(favoritoRepository.listarNumerosComEstrela()).thenReturn(List.of(NUMERO));
        when(caixaCsvService.buscarResumos(List.of(NUMERO))).thenReturn(Map.of());
        when(snapshotRepository.findById(NUMERO)).thenReturn(Optional.of(snapshotNaPublicacao()));

        assertThat(servico().compararPublicacaoAtual()).isTrue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MudancaDetectada>> mudancas = ArgumentCaptor.forClass(List.class);
        verify(eventoService).registrar(eq(NUMERO), mudancas.capture());
        assertThat(mudancas.getValue()).extracting(MudancaDetectada::tipo).containsExactly(TipoEvento.ENCERRADA);
    }

    @Test
    void publicacaoJaVistaNaoEComparadaDeNovo() throws Exception {
        when(caixaCsvService.obterPublicacaoAtual()).thenReturn(new PublicacaoAtual(HOJE, 1000));
        when(publicacaoRepository.existsById(HOJE)).thenReturn(true);

        assertThat(servico().compararPublicacaoAtual()).isFalse();
        verify(publicacaoRepository, never()).save(any());
    }

    @Test
    void primeiraObservacaoSoGuardaOSnapshot() throws Exception {
        ultimaValidaCom(1000);
        when(caixaCsvService.obterPublicacaoAtual()).thenReturn(new PublicacaoAtual(HOJE, 1000));
        when(favoritoRepository.listarNumerosComEstrela()).thenReturn(List.of(NUMERO));
        ResumoImovelCaixa resumo = new ResumoImovelCaixa(NUMERO, "PR", "LONDRINA", "CENTRO", "RUA A, 1",
                new BigDecimal("150000.00"), new BigDecimal("200000.00"), new BigDecimal("25"),
                "Venda Online", "Apartamento", "https://venda-imoveis.caixa.gov.br/x", "Sim");
        when(caixaCsvService.buscarResumos(List.of(NUMERO))).thenReturn(Map.of(NUMERO, resumo));
        when(snapshotRepository.findById(NUMERO)).thenReturn(Optional.empty());

        servico().compararPublicacaoAtual();

        verify(snapshotRepository).save(any(ImovelSnapshot.class));
        verify(eventoService).registrar(NUMERO, List.of());
    }
}
