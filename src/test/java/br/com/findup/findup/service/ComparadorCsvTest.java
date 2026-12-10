package br.com.findup.findup.service;

import br.com.findup.findup.entity.OrigemEvento;
import br.com.findup.findup.entity.TipoEvento;
import br.com.findup.findup.service.ComparadorCsv.EstadoCsv;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComparadorCsvTest {

    private static final String NUMERO = "8787710707197";
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 9);

    private static EstadoCsv estado(String preco, String modalidade, String financiamento, String endereco) {
        return new EstadoCsv(true, new BigDecimal(preco), new BigDecimal("200000.00"), modalidade, financiamento, endereco);
    }

    private final EstadoCsv base = estado("150000.00", "Venda Online", "Sim", "RUA DAS FLORES, N. 10");

    @Test
    void primeiraObservacaoNaoGeraEvento() {
        assertThat(ComparadorCsv.comparar(NUMERO, null, base, HOJE)).isEmpty();
    }

    @Test
    void precoMudouGeraEventoImportanteComDescontoRecalculado() {
        List<MudancaDetectada> mudancas = ComparadorCsv.comparar(NUMERO, base,
                estado("140000.00", "Venda Online", "Sim", "RUA DAS FLORES, N. 10"), HOJE);

        assertThat(mudancas).singleElement().satisfies(m -> {
            assertThat(m.tipo()).isEqualTo(TipoEvento.PRECO);
            assertThat(m.tipo().prioridade()).hasToString("IMPORTANTE");
            assertThat(m.origem()).isEqualTo(OrigemEvento.CSV);
            assertThat(m.valorAnterior()).contains("150.000,00").contains("25% de desconto");
            assertThat(m.valorNovo()).contains("140.000,00").contains("30% de desconto");
        });
    }

    @Test
    void modalidadeEFinanciamentoGeramOsTiposCertos() {
        List<MudancaDetectada> mudancas = ComparadorCsv.comparar(NUMERO, base,
                estado("150000.00", "Venda Direta Online", "Não", "RUA DAS FLORES, N. 10"), HOJE);

        assertThat(mudancas).extracting(MudancaDetectada::tipo)
                .containsExactly(TipoEvento.MODALIDADE, TipoEvento.PAGAMENTO);
    }

    @Test
    void avaliacaoEEnderecoSaoInformativos() {
        EstadoCsv atual = new EstadoCsv(true, new BigDecimal("150000.00"), new BigDecimal("210000.00"),
                "Venda Online", "Sim", "RUA DAS PALMEIRAS, N. 10");

        assertThat(ComparadorCsv.comparar(NUMERO, base, atual, HOJE))
                .extracting(MudancaDetectada::tipo, MudancaDetectada::campo)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(TipoEvento.OUTRO, "valorAvaliacao"),
                        org.assertj.core.groups.Tuple.tuple(TipoEvento.OUTRO, "endereco"));
    }

    @Test
    void diferencaSoDeFormatacaoNaoGeraEvento() {
        EstadoCsv atual = estado("150000.0", "  venda   ONLINE ", "SIM", "Rua das Flôres,  n. 10");

        assertThat(ComparadorCsv.comparar(NUMERO, base, atual, HOJE)).isEmpty();
    }

    @Test
    void dadoAusenteNaoEMudanca() {
        EstadoCsv atual = new EstadoCsv(true, null, null, null, null, null);

        assertThat(ComparadorCsv.comparar(NUMERO, base, atual, HOJE)).isEmpty();
    }

    @Test
    void imovelQueSaiuDaPublicacaoGeraEncerradaUmaVez() {
        EstadoCsv ausente = EstadoCsv.ausente(base);

        List<MudancaDetectada> mudancas = ComparadorCsv.comparar(NUMERO, base, ausente, HOJE);
        assertThat(mudancas).singleElement().extracting(MudancaDetectada::tipo).isEqualTo(TipoEvento.ENCERRADA);

        // Na publicação seguinte continua ausente: não repete o alerta.
        assertThat(ComparadorCsv.comparar(NUMERO, ausente, ausente, HOJE.plusDays(1))).isEmpty();
    }

    @Test
    void chaveDeDeduplicacaoIncluiAPublicacao() {
        EstadoCsv atual = estado("140000.00", "Venda Online", "Sim", "RUA DAS FLORES, N. 10");

        String hoje = ComparadorCsv.comparar(NUMERO, base, atual, HOJE).getFirst().chaveDeduplicacao();
        String amanha = ComparadorCsv.comparar(NUMERO, base, atual, HOJE.plusDays(1)).getFirst().chaveDeduplicacao();

        assertThat(hoje).isNotEqualTo(amanha).contains(NUMERO).contains("PRECO");
    }
}
