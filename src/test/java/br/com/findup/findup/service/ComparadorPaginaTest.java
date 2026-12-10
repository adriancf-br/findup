package br.com.findup.findup.service;

import br.com.findup.findup.entity.TipoEvento;
import br.com.findup.findup.service.ComparadorPagina.EstadoPagina;
import br.com.findup.findup.service.ComparadorPagina.Resultado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static br.com.findup.findup.service.ComparadorPagina.DISPONIVEL;
import static br.com.findup.findup.service.ComparadorPagina.ENCERRADA;
import static br.com.findup.findup.service.ComparadorPagina.RETIRADO;
import static org.assertj.core.api.Assertions.assertThat;

class ComparadorPaginaTest {

    private static final String NUMERO = "1444419876543";
    private static final LocalDateTime FIM = LocalDateTime.of(2026, 12, 11, 18, 0);

    private static EstadoPagina pagina(Integer lances, String despesas) {
        return new EstadoPagina(DISPONIVEL, FIM, null, lances, lances == null || lances == 0 ? null : new BigDecimal("312000.00"), despesas);
    }

    @Test
    void primeiraObservacaoSoCriaOSnapshot() {
        Resultado r = ComparadorPagina.comparar(NUMERO, null, pagina(3, "CEF_QUITA"), FIM.minusHours(1));

        assertThat(r.mudancas()).isEmpty();
        assertThat(r.estado().lances()).isEqualTo(3);
        assertThat(r.estado().marcoPrazo()).isEqualTo(2); // guarda o marco já cruzado para não avisar depois
    }

    @Test
    void entrarEmDisputaGeraEventoUrgente() {
        Resultado r = ComparadorPagina.comparar(NUMERO, pagina(0, null), pagina(1, null), FIM.minusDays(5));

        assertThat(r.mudancas()).singleElement().satisfies(m -> {
            assertThat(m.tipo()).isEqualTo(TipoEvento.DISPUTA);
            assertThat(m.tipo().prioridade()).hasToString("URGENTE");
            assertThat(m.valorAnterior()).isEqualTo("Sem lances");
            assertThat(m.valorNovo()).startsWith("1 lance");
        });
    }

    @Test
    void cadaLanceNovoGeraUmEvento() {
        Resultado r = ComparadorPagina.comparar(NUMERO, pagina(1, null), pagina(3, null), FIM.minusDays(5));

        assertThat(r.mudancas()).singleElement().extracting(MudancaDetectada::chaveDeduplicacao).asString().endsWith("|3");
        assertThat(ComparadorPagina.comparar(NUMERO, pagina(3, null), pagina(3, null), FIM.minusDays(5)).mudancas()).isEmpty();
    }

    @Test
    void lancesNaoLidosNaoApagamOValorAnterior() {
        Resultado r = ComparadorPagina.comparar(NUMERO, pagina(3, null), pagina(null, null), FIM.minusDays(5));

        assertThat(r.mudancas()).isEmpty();
        assertThat(r.estado().lances()).isEqualTo(3);
    }

    @Test
    void marcosDe48h24hE2hGeramUmEventoCadaSemRepetir() {
        List<LocalDateTime> leituras = List.of(
                FIM.minusHours(60), FIM.minusHours(47), FIM.minusHours(40), FIM.minusHours(23),
                FIM.minusHours(20), FIM.minusMinutes(110), FIM.minusMinutes(30));
        EstadoPagina anterior = ComparadorPagina.comparar(NUMERO, null, pagina(0, null), FIM.minusHours(72)).estado();
        List<String> prazos = new ArrayList<>();
        for (LocalDateTime agora : leituras) {
            Resultado r = ComparadorPagina.comparar(NUMERO, anterior, pagina(0, null), agora);
            r.mudancas().stream().filter(m -> m.tipo() == TipoEvento.PRAZO).forEach(m -> prazos.add(m.valorNovo()));
            anterior = r.estado();
        }

        assertThat(prazos).hasSize(3);
        assertThat(prazos.get(0)).endsWith("(menos de 48h)");
        assertThat(prazos.get(1)).endsWith("(menos de 24h)");
        assertThat(prazos.get(2)).endsWith("(menos de 2h)");
    }

    @Test
    void novoPrazoReiniciaOsMarcos() {
        EstadoPagina anterior = new EstadoPagina(DISPONIVEL, FIM, 2, 0, null, null);
        EstadoPagina segundoLeilao = new EstadoPagina(DISPONIVEL, FIM.plusDays(7), null, 0, null, null);

        Resultado r = ComparadorPagina.comparar(NUMERO, anterior, segundoLeilao, FIM.plusDays(7).minusHours(30));

        assertThat(r.mudancas()).extracting(MudancaDetectada::tipo).containsExactly(TipoEvento.PRAZO);
    }

    @Test
    void vendaEncerradaOuRetiradaGeraEncerradaUmaVez() {
        EstadoPagina encerrada = new EstadoPagina(ENCERRADA, FIM, null, 3, null, null);

        Resultado r = ComparadorPagina.comparar(NUMERO, pagina(3, null), encerrada, FIM.plusMinutes(5));
        assertThat(r.mudancas()).singleElement().extracting(MudancaDetectada::tipo).isEqualTo(TipoEvento.ENCERRADA);

        EstadoPagina retirado = new EstadoPagina(RETIRADO, null, null, null, null, null);
        assertThat(ComparadorPagina.comparar(NUMERO, r.estado(), retirado, FIM.plusDays(1)).mudancas()).isEmpty();
    }

    @Test
    void despesasMudaramGeraEventoImportante() {
        Resultado r = ComparadorPagina.comparar(NUMERO, pagina(0, "CEF_QUITA"), pagina(0, "CEF_NAO_PAGA"), FIM.minusDays(5));

        assertThat(r.mudancas()).singleElement().satisfies(m -> {
            assertThat(m.tipo()).isEqualTo(TipoEvento.DESPESAS);
            assertThat(m.valorAnterior()).isEqualTo("CEF quita IPTU e condomínio");
        });
    }

    @Test
    void despesasNaoIdentificadasNaoSaoMudanca() {
        assertThat(ComparadorPagina.comparar(NUMERO, pagina(0, "CEF_QUITA"), pagina(0, null), FIM.minusDays(5)).mudancas())
                .isEmpty();
    }
}
