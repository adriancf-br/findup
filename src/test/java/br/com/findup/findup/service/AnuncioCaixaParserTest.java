package br.com.findup.findup.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Trechos reduzidos de páginas reais de detalhe da Caixa (estrutura observada em 12/2026). */
class AnuncioCaixaParserTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 8, 23, 0);

    private static String pagina(String blocoModalidade, String script, String pagamento, String despesas) {
        return "<html><body><h5 style=\"margin-bottom: 0.5rem; color: #006bae;\"> LONDON GARDEN <input type=\"hidden\" name=\"x\"></h5>"
                + "<div class='content'>"
                + "<p>Valor de avaliação: R$ 185.000,00<br /><b>Valor mínimo de venda: R$ 111.816,50</b> ( desconto de 39,56%)</p>"
                + "<p><span>Tipo de imóvel: <strong>Apartamento</strong></span><br>"
                + "<span>Número do imóvel: <strong>878771070421-0</strong></span><br>"
                + "<span>Averbação dos leilões negativos: <strong>\n Averbado\n </strong></span><br>\n </p>"
                + "<div class=\"related-box\" style=\"padding: 20px;\">" + blocoModalidade
                + "<p style='margin-bottom: 0.5em;'><strong>Endereço:</strong><br> RUA X, LONDRINA - PARANA</p>"
                + "<p><strong>FORMAS DE PAGAMENTO ACEITAS:</strong><br>" + pagamento + "</p>"
                + "<p><strong>REGRAS PARA PAGAMENTO DAS DESPESAS (caso existam):</strong><br>" + despesas + "</p>"
                + "<a>Corretores credenciados</a></div></div>"
                + "<script>function carregaContador(){ $.post(\"venda-online/carregaContador.asp\",{ strLista: " + script
                + ".replaceAll('@@', '_') }); }</script></body></html>";
    }

    private static final String PAGAMENTO_COMPLETO =
            "<i></i> Recursos próprios.<br><i></i> Permite utilização de FGTS. Consulte condições e enquadramento.<br>"
            + "<i></i> Permite financiamento - SBPE. Consulte condições antes de efetuar a proposta.";
    private static final String DESPESAS_10 =
            "<i></i> Imóvel participante da Campanha Blue Friday Imóveis CAIXA - Condomínio: Sob responsabilidade do comprador, "
            + "até o limite de 10% em relação ao valor de avaliação do imóvel. A CAIXA realizará o pagamento apenas do valor "
            + "que exceder o limite de 10% do valor de avaliação. Tributos: Sob responsabilidade do comprador, quando o débito "
            + "for inferior a 10% do valor de avaliação. A CAIXA paga integralmente quando o débito for superior a 10% do valor de avaliação.";

    @Test
    void compraDiretaSemPrazo() {
        var dados = AnuncioCaixaParser.ler(pagina("<div id='divContador'></div>",
                "(\"1@@\" + \"\" + \"||\" + \"0,00\")", PAGAMENTO_COMPLETO, DESPESAS_10), AGORA);
        assertTrue(dados.paginaValida());
        assertEquals("Compra Direta", dados.modalidade());
        assertNull(dados.dataEncerramento());
        assertEquals(new BigDecimal("111816.50"), dados.preco());
        assertEquals("Averbado", dados.averbacao());
        assertTrue(dados.aceitaFgts());
        assertTrue(dados.aceitaFinanciamento());
        assertEquals(AnuncioCaixaParser.DESPESAS_ATE_10, dados.despesas());
        assertFalse(dados.regraTributos().contains("Corretores"));
        assertEquals("LONDON GARDEN", dados.titulo());
    }

    @Test
    void nomeDoImovelIgnoraCidadeEBairro() {
        assertEquals("LONDON GARDEN", AnuncioCaixaParser.nomeDoImovel("LONDON GARDEN", "LONDRINA"));
        assertNull(AnuncioCaixaParser.nomeDoImovel("ALMIRANTE TAMANDARE - MATO DENTRO", "ALMIRANTE TAMANDARÉ"));
        assertNull(AnuncioCaixaParser.nomeDoImovel("  ", "LONDRINA"));
    }

    @Test
    void vendaOnlineComRelogio() {
        var dados = AnuncioCaixaParser.ler(pagina("<div id='divContador'></div>",
                "(\"1@@\" + \"09/12/2026 18:00:00\" + \"||\" + \"0,00\")",
                "<i></i> Exclusivamente à vista (somente recursos próprios).",
                "<i></i> Tributos e condomínio: A CAIXA pagará integralmente."), AGORA);
        assertEquals("Venda Online", dados.modalidade());
        assertTrue(dados.vendaOnline());
        assertEquals(LocalDateTime.of(2026, 12, 9, 18, 0), dados.dataEncerramento());
        assertFalse(dados.aceitaFgts());
        assertFalse(dados.aceitaFinanciamento());
        assertEquals(AnuncioCaixaParser.DESPESAS_CEF_QUITA, dados.despesas());
    }

    @Test
    void leilaoEscolheProximaData() {
        String bloco = "<div style='padding-bottom:15px;position:relative'><div class='control-span-12_12'>"
                + "<span style='color: #4c556c;font-size: 14pt;'><b>Leilão SFI</b></span></div></div>"
                + "<span><i class='fa fa-gavel'></i> Data do 1º Leilão - 08/12/2026 - 10h00</span><br />"
                + "<span><i class='fa fa-gavel'></i> Data do 2º Leilão - 17/12/2026 - 10h00</span>";
        var dados = AnuncioCaixaParser.ler(pagina(bloco, "(\"1@@\" + \"\" + \"||\" + \"0,00\")",
                "<i></i> Recursos próprios.",
                "<i></i> Condomínio: Sob responsabilidade do comprador. Tributos: Sob responsabilidade do comprador."), AGORA);
        assertEquals("Leilão SFI", dados.modalidade());
        assertEquals(2, dados.etapaLeilao());
        assertEquals(LocalDateTime.of(2026, 12, 17, 10, 0), dados.dataEncerramento());
        assertEquals(AnuncioCaixaParser.DESPESAS_CEF_NAO_PAGA, dados.despesas());
    }

    @Test
    void leilaoUsaPrecoDaProximaEtapa() {
        String html = "<p>Valor de avaliação: R$ 148.492,00<br /><b>Valor mínimo de venda 1º Leilão: R$ 148.492,00</b>"
                + "<br />Valor mínimo de venda 2º Leilão: R$ 89.095,20</p><span>Número do imóvel: <strong>844440314644-6</strong></span>"
                + "<span style='color: #4c556c;font-size: 14pt;'><b>Leilão SFI</b></span>"
                + "<span><i class='fa fa-gavel'></i> Data do 1º Leilão - 08/12/2026 - 10h00</span><br />"
                + "<span><i class='fa fa-gavel'></i> Data do 2º Leilão - 17/12/2026 - 10h00</span>";
        var dados = AnuncioCaixaParser.ler(html, AGORA);
        assertEquals(2, dados.etapaLeilao());
        assertEquals(new BigDecimal("89095.20"), dados.preco());
    }

    @Test
    void licitacao() {
        String bloco = "<span style='color: #4c556c;font-size: 14pt;'><b>Licitação Aberta</b></span>"
                + "<span><i class='fa fa-gavel'></i> Data da Licitação Aberta - 07/01/2027 - 10h00</span>";
        var dados = AnuncioCaixaParser.ler(pagina(bloco, "(\"1@@\" + \"\" + \"||\" + \"0,00\")", "", ""), AGORA);
        assertEquals("Licitação Aberta", dados.modalidade());
        assertEquals(LocalDateTime.of(2027, 1, 7, 10, 0), dados.dataEncerramento());
    }

    @Test
    void vendaEncerrada() {
        String html = pagina("<div id='divContador'></div>", "(\"1@@\" + \"\" + \"||\" + \"0,00\")", "", "")
                .replace("<a>Corretores", "<span style='color:red'>Venda online encerrada em 08/12/2026 18:00:00.</span><a>Corretores");
        var dados = AnuncioCaixaParser.ler(html, AGORA);
        assertTrue(dados.encerrada());
        assertEquals("08/12/2026 18:00", dados.encerradaEm());
    }

    @Test
    void gravameAverbadoNaMatricula() {
        String despesas = "<i></i> Condomínio: Sob responsabilidade do comprador.<br>"
                + "<i></i> Imóvel com gravame/penhora/indisponibilidade averbada na matrícula. "
                + "A baixa é de responsabilidade da CAIXA.<br>";
        var dados = AnuncioCaixaParser.ler(pagina("<div id='divContador'></div>",
                "(\"1@@\" + \"\" + \"||\" + \"0,00\")", PAGAMENTO_COMPLETO, despesas), AGORA);
        assertTrue(dados.gravame());
        assertEquals("Imóvel com gravame/penhora/indisponibilidade averbada na matrícula. "
                + "A baixa é de responsabilidade da CAIXA.", dados.gravameTexto());
        assertFalse(dados.regraCondominio().contains("gravame"));
    }

    @Test
    void semGravame() {
        var dados = AnuncioCaixaParser.ler(pagina("<div id='divContador'></div>",
                "(\"1@@\" + \"\" + \"||\" + \"0,00\")", PAGAMENTO_COMPLETO, DESPESAS_10), AGORA);
        assertFalse(dados.gravame());
        assertNull(dados.gravameTexto());
    }

    @Test
    void lances() {
        assertEquals(0, AnuncioCaixaParser.lerLances("Não há dados.").quantidade());
        assertNull(AnuncioCaixaParser.lerLances("Fechar a seção").quantidade());
        var lances = AnuncioCaixaParser.lerLances("<table><tr><td>R$ 300.812,35</td></tr><tr><td>R$ 312.000,00</td></tr></table>");
        assertEquals(2, lances.quantidade());
        assertEquals(new BigDecimal("312000.00"), lances.ultimo());
    }

    @Test
    void paginaBloqueada() {
        var dados = AnuncioCaixaParser.ler("<html>Radware Bot Manager captcha</html>", AGORA);
        assertTrue(dados.bloqueada());
        assertFalse(dados.paginaValida());
    }

    @Test
    void imovelRetiradoNaoEConfundidoComPaginaDiferente() {
        var retirado = AnuncioCaixaParser.ler("<html><body><p>O imóvel que você procura não está mais disponível para venda.</p></body></html>", null);
        var outroFormato = AnuncioCaixaParser.ler("<html><body><p>Página em manutenção</p></body></html>", null);

        assertTrue(retirado.retirado());
        assertFalse(outroFormato.retirado());
        assertFalse(outroFormato.paginaValida());
    }
}
