package br.com.findup.findup.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lê a página de detalhe de um imóvel no site de vendas da Caixa
 * (venda-imoveis.caixa.gov.br/sistema/detalhe-imovel.asp).
 *
 * Não depende do Spring para poder ser testado isoladamente. Estrutura observada em 12/2026:
 * <ul>
 *   <li>Venda Online e Compra Direta: o script da página chama
 *       {@code carregaContador()} com {@code strLista: ("1@@" + "dd/MM/yyyy HH:mm:ss" + "||" + "...")}.
 *       Com data preenchida é Venda Online e a data é o fim do relógio "Tempo restante";
 *       sem data é Compra Direta (sem prazo).</li>
 *   <li>Leilão e Licitação: título em {@code <b>Leilão SFI</b>} / {@code <b>Licitação Aberta</b>}
 *       e linhas "Data do 1º Leilão - dd/MM/yyyy - 10h00".</li>
 *   <li>Venda encerrada: mensagem "Venda online encerrada em dd/MM/yyyy HH:mm:ss".</li>
 *   <li>Lances: resposta de {@code venda-online/carregaLances.asp}; "Não há dados." quando não há lances.</li>
 *   <li>Gravame: linha "Imóvel com gravame/penhora/indisponibilidade averbada na matrícula..." nas regras do anúncio.</li>
 * </ul>
 */
public final class AnuncioCaixaParser {

    public static final String DESPESAS_CEF_QUITA = "CEF_QUITA";
    public static final String DESPESAS_ATE_10 = "COMPRADOR_ATE_10";
    public static final String DESPESAS_CEF_NAO_PAGA = "CEF_NAO_PAGA";
    public static final String DESPESAS_NAO_IDENTIFICADA = "NAO_IDENTIFICADA";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm[:ss]");

    private static final Pattern STR_LISTA = Pattern.compile(
            "strLista\\s*:\\s*\\(\\s*\"1@@\"\\s*\\+\\s*\"([^\"]*)\"\\s*\\+\\s*\"\\|\\|\"\\s*\\+\\s*\"([^\"]*)\"");
    private static final Pattern TITULO_MODALIDADE = Pattern.compile(
            "(?i)font-size:\\s*14pt;?['\"]\\s*>\\s*<b>\\s*([^<]+?)\\s*</b>");
    private static final Pattern DATA_LEILAO = Pattern.compile(
            "(?i)Data do ([12])\\s*[ºo°]\\s*Leil[ãa]o\\s*-\\s*(\\d{2}/\\d{2}/\\d{4})\\s*-\\s*(\\d{1,2})h(\\d{2})");
    private static final Pattern DATA_LICITACAO = Pattern.compile(
            "(?i)Data da Licita[çc][ãa]o(?: Aberta)?\\s*-\\s*(\\d{2}/\\d{2}/\\d{4})\\s*-\\s*(\\d{1,2})h(\\d{2})");
    private static final Pattern ENCERRADA = Pattern.compile(
            "(?i)encerrad[ao] em\\s*(\\d{2}/\\d{2}/\\d{4})(?:\\s+(\\d{2}:\\d{2})(?::\\d{2})?)?");
    private static final Pattern AVERBACAO = Pattern.compile(
            "(?i)Averba[çc][ãa]o dos leil[õo]es negativos:\\s*([^\\n]+)");
    private static final Pattern PRECO = Pattern.compile(
            "(?i)Valor m[íi]nimo de venda:\\s*R\\$\\s*([\\d.]+,\\d{2})");
    private static final Pattern PRECO_LEILAO = Pattern.compile(
            "(?i)Valor m[íi]nimo de venda ([12])\\s*[ºo°]\\s*Leil[ãa]o:\\s*R\\$\\s*([\\d.]+,\\d{2})");
    private static final Pattern SECAO_DESPESAS = Pattern.compile(
            "(?is)REGRAS PARA PAGAMENTO DAS DESPESAS[^:]*:(.*?)(?=Corretores credenciados|Regras da Venda Online|Fazer uma proposta|$)");
    private static final Pattern TRIBUTOS_E_CONDOMINIO = Pattern.compile(
            "(?is)Tributos e condom[ií]nio\\s*:\\s*(.*?)(?=Im[óo]vel com|Regulariza|$)");
    private static final Pattern REGRA_CONDOMINIO = Pattern.compile(
            "(?is)Condom[ií]nio\\s*:\\s*(.*?)(?=Tributos\\s*:|Im[óo]vel com|Regulariza|$)");
    private static final Pattern REGRA_TRIBUTOS = Pattern.compile(
            "(?is)Tributos\\s*:\\s*(.*?)(?=Condom[ií]nio\\s*:|Im[óo]vel com|Regulariza|$)");
    private static final Pattern TITULO_IMOVEL = Pattern.compile("(?is)<h5[^>]*>\\s*([^<]+?)\\s*<input");
    private static final Pattern GRAVAME = Pattern.compile(
            "(?i)Im[óo]vel com (?:gravame|penhora|indisponibilidade)[^\n]*");
    private static final Pattern VALOR_REAL = Pattern.compile("R\\$\\s*([\\d.]+,\\d{2})");

    private AnuncioCaixaParser() {
    }

    /** Dados lidos de uma página de detalhe. */
    public record DadosAnuncio(
            boolean paginaValida,
            boolean bloqueada,
            String modalidade,
            Integer etapaLeilao,
            LocalDateTime dataEncerramento,
            boolean encerrada,
            String encerradaEm,
            BigDecimal preco,
            String averbacao,
            boolean aceitaFgts,
            boolean aceitaFinanciamento,
            String despesas,
            String regraCondominio,
            String regraTributos,
            String titulo,
            boolean gravame,
            String gravameTexto,
            boolean retirado
    ) {
        public boolean vendaOnline() {
            return "Venda Online".equalsIgnoreCase(modalidade);
        }
    }

    /** Quantidade de lances e maior valor encontrado; {@code quantidade == null} quando não foi possível ler. */
    public record Lances(Integer quantidade, BigDecimal ultimo) {
        public static final Lances DESCONHECIDO = new Lances(null, null);
    }

    public static DadosAnuncio ler(String html, LocalDateTime agora) {
        String bruto = html == null ? "" : html;
        String texto = extrairTexto(bruto);
        String normalizado = normalizar(texto);

        boolean bloqueada = normalizado.contains("captcha") || normalizado.contains("radware")
                || normalizado.contains("bot manager");
        boolean valida = !bloqueada && normalizado.contains("numero do imovel");
        // Mensagem da Caixa para imóvel vendido ou retirado. Distinta de "página em outro formato",
        // que é falha de leitura e nunca pode virar alerta de venda encerrada.
        boolean retirado = !bloqueada && normalizado.contains("nao esta mais disponivel para venda");

        // Modalidade e prazo
        String modalidade = null;
        Integer etapa = null;
        LocalDateTime fim = null;

        Matcher titulo = TITULO_MODALIDADE.matcher(bruto);
        if (titulo.find()) modalidade = limparEspacos(desescapar(titulo.group(1)));

        Matcher lista = STR_LISTA.matcher(bruto);
        if ((modalidade == null || modalidade.isBlank()) && lista.find()) {
            String data = lista.group(1).trim();
            if (data.isEmpty()) {
                modalidade = "Compra Direta";
            } else {
                modalidade = "Venda Online";
                fim = parseDataHora(data);
            }
        }

        if (modalidade != null && normalizar(modalidade).startsWith("leilao")) {
            List<LocalDateTime> datas = new ArrayList<>(2);
            List<Integer> etapas = new ArrayList<>(2);
            Matcher leilao = DATA_LEILAO.matcher(texto);
            while (leilao.find()) {
                LocalDateTime dataLeilao = parseDataHora(leilao.group(2) + " "
                        + String.format(Locale.ROOT, "%02d:%s", Integer.parseInt(leilao.group(3)), leilao.group(4)));
                if (dataLeilao != null) {
                    datas.add(dataLeilao);
                    etapas.add(Integer.valueOf(leilao.group(1)));
                }
            }
            for (int i = 0; i < datas.size(); i++) {
                if (agora == null || datas.get(i).isAfter(agora)) {
                    fim = datas.get(i);
                    etapa = etapas.get(i);
                    break;
                }
            }
            if (fim == null && !datas.isEmpty()) {
                fim = datas.get(datas.size() - 1);
                etapa = etapas.get(etapas.size() - 1);
            }
        } else if (modalidade != null && normalizar(modalidade).startsWith("licitacao")) {
            Matcher licitacao = DATA_LICITACAO.matcher(texto);
            if (licitacao.find()) {
                fim = parseDataHora(licitacao.group(1) + " "
                        + String.format(Locale.ROOT, "%02d:%s", Integer.parseInt(licitacao.group(2)), licitacao.group(3)));
            }
        }

        // Venda encerrada
        boolean encerrada = false;
        String encerradaEm = null;
        Matcher enc = ENCERRADA.matcher(texto);
        if (enc.find()) {
            encerrada = true;
            encerradaEm = enc.group(1) + (enc.group(2) == null ? "" : " " + enc.group(2));
        }

        // Valores e documentação
        BigDecimal preco = null;
        Matcher precoMatcher = PRECO.matcher(texto);
        if (precoMatcher.find()) preco = parseValor(precoMatcher.group(1));
        Matcher precoLeilao = PRECO_LEILAO.matcher(texto);
        while (precoLeilao.find()) {
            int etapaPreco = Integer.parseInt(precoLeilao.group(1));
            if (preco == null || (etapa != null && etapa == etapaPreco)) preco = parseValor(precoLeilao.group(2));
        }

        String averbacao = null;
        Matcher averb = AVERBACAO.matcher(texto);
        if (averb.find()) averbacao = limparEspacos(averb.group(1));

        // Formas de pagamento
        boolean fgts = normalizado.contains("permite utilizacao de fgts");
        boolean financiamento = normalizado.contains("permite financiamento");

        // Despesas (condomínio e IPTU)
        String regraCondominio = "";
        String regraTributos = "";
        String despesas = DESPESAS_NAO_IDENTIFICADA;
        Matcher secao = SECAO_DESPESAS.matcher(texto);
        if (secao.find()) {
            String regras = secao.group(1).trim();
            Matcher ambos = TRIBUTOS_E_CONDOMINIO.matcher(regras);
            if (ambos.find()) {
                regraCondominio = limparEspacos(ambos.group(1));
                regraTributos = regraCondominio;
            } else {
                Matcher cond = REGRA_CONDOMINIO.matcher(regras);
                if (cond.find()) regraCondominio = limparEspacos(cond.group(1));
                Matcher trib = REGRA_TRIBUTOS.matcher(regras);
                if (trib.find()) regraTributos = limparEspacos(trib.group(1));
            }
            despesas = combinar(classificarRegra(regraCondominio), classificarRegra(regraTributos));
        }

        String tituloImovel = null;
        Matcher tituloMatcher = TITULO_IMOVEL.matcher(bruto);
        if (tituloMatcher.find()) tituloImovel = limparEspacos(desescapar(tituloMatcher.group(1)));

        // Gravame, penhora ou indisponibilidade averbada na matrícula
        String gravameTexto = null;
        Matcher gravame = GRAVAME.matcher(texto);
        if (gravame.find()) gravameTexto = limparEspacos(gravame.group());

        return new DadosAnuncio(valida, bloqueada, modalidade, etapa, fim, encerrada, encerradaEm,
                preco, averbacao, fgts, financiamento, despesas, regraCondominio, regraTributos, tituloImovel,
                gravameTexto != null, gravameTexto, retirado);
    }

    /** Interpreta a resposta de venda-online/carregaLances.asp. */
    public static Lances lerLances(String resposta) {
        if (resposta == null) return Lances.DESCONHECIDO;
        String normalizado = normalizar(extrairTexto(resposta));
        if (normalizado.contains("nao ha dados") || normalizado.contains("nenhum lance")) {
            return new Lances(0, null);
        }
        if (normalizado.contains("fechar a secao") || normalizado.contains("ocorreu")) {
            return Lances.DESCONHECIDO;
        }
        Matcher valores = VALOR_REAL.matcher(resposta);
        int quantidade = 0;
        BigDecimal maior = null;
        while (valores.find()) {
            BigDecimal valor = parseValor(valores.group(1));
            if (valor == null) continue;
            quantidade++;
            if (maior == null || valor.compareTo(maior) > 0) maior = valor;
        }
        return quantidade == 0 ? Lances.DESCONHECIDO : new Lances(quantidade, maior);
    }

    static String classificarRegra(String regra) {
        if (regra == null || regra.isBlank()) return DESPESAS_NAO_IDENTIFICADA;
        String n = normalizar(regra);
        if (n.contains("10%")) return DESPESAS_ATE_10;
        boolean caixaPaga = n.contains("caixa pagara integralmente") || n.contains("caixa paga integralmente")
                || n.contains("pagara integralmente") || n.contains("paga integralmente");
        boolean comprador = n.contains("responsabilidade do comprador") || n.contains("por conta do comprador");
        if (caixaPaga && !comprador) return DESPESAS_CEF_QUITA;
        if (comprador) return DESPESAS_CEF_NAO_PAGA;
        return DESPESAS_NAO_IDENTIFICADA;
    }

    /** Junta condomínio e IPTU numa só classificação, usando a menos favorável ao comprador. */
    static String combinar(String condominio, String tributos) {
        int a = peso(condominio);
        int b = peso(tributos);
        if (a < 0 && b < 0) return DESPESAS_NAO_IDENTIFICADA;
        int pior = Math.max(a, b);
        return switch (pior) {
            case 0 -> DESPESAS_CEF_QUITA;
            case 1 -> DESPESAS_ATE_10;
            default -> DESPESAS_CEF_NAO_PAGA;
        };
    }

    private static int peso(String classificacao) {
        return switch (classificacao) {
            case DESPESAS_CEF_QUITA -> 0;
            case DESPESAS_ATE_10 -> 1;
            case DESPESAS_CEF_NAO_PAGA -> 2;
            default -> -1;
        };
    }

    static String extrairTexto(String html) {
        String semScripts = html.replaceAll("(?is)<script\\b[^>]*>.*?</script>", " ")
                .replaceAll("(?is)<style\\b[^>]*>.*?</style>", " ")
                .replaceAll("(?i)<br\\s*/?>|</p>|</div>|</li>|</tr>|</span>", " \n ")
                .replaceAll("(?s)<[^>]+>", " ");
        return desescapar(semScripts)
                .replace(' ', ' ')
                .replaceAll("[ \\t\\x0B\\f\\r]+", " ")
                .replaceAll("\\s*\\n\\s*", "\n")
                .trim();
    }

    private static String desescapar(String texto) {
        if (texto == null || texto.indexOf('&') < 0) return texto;
        String r = texto.replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&#39;", "'")
                .replace("&ordm;", "º").replace("&ccedil;", "ç").replace("&atilde;", "ã")
                .replace("&otilde;", "õ").replace("&aacute;", "á").replace("&eacute;", "é")
                .replace("&iacute;", "í").replace("&oacute;", "ó").replace("&uacute;", "ú")
                .replace("&ecirc;", "ê").replace("&ocirc;", "ô").replace("&agrave;", "à");
        Matcher numerico = Pattern.compile("&#(\\d{2,5});").matcher(r);
        StringBuilder sb = new StringBuilder();
        while (numerico.find()) {
            numerico.appendReplacement(sb, Matcher.quoteReplacement(
                    String.valueOf((char) Integer.parseInt(numerico.group(1)))));
        }
        numerico.appendTail(sb);
        return sb.toString();
    }

    /**
     * Nome do imóvel (em geral o condomínio). A Caixa usa "CIDADE - BAIRRO" quando não há nome;
     * nesse caso devolve nulo para que a tela use o bairro.
     */
    public static String nomeDoImovel(String titulo, String cidade) {
        if (titulo == null || titulo.isBlank()) return null;
        String t = normalizar(titulo);
        String c = normalizar(cidade);
        if (!c.isEmpty() && (t.equals(c) || t.startsWith(c + " -") || t.startsWith(c + "-"))) return null;
        return titulo.trim();
    }

    static String normalizar(String texto) {
        return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String limparEspacos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\s+", " ").trim();
    }

    private static LocalDateTime parseDataHora(String texto) {
        try {
            return LocalDateTime.parse(texto.trim(), DATA_HORA);
        } catch (DateTimeParseException | NullPointerException e) {
            return null;
        }
    }

    private static BigDecimal parseValor(String valor) {
        try {
            return new BigDecimal(valor.replace(".", "").replace(",", "."));
        } catch (Exception e) {
            return null;
        }
    }
}
