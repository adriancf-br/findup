package br.com.findup.findup.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GarimpoService {

    private static final int LIMITE_IMOVEIS = 10;
    private static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final Pattern DATA_EVENTO = Pattern.compile(
            "(?i)(?:data da licitação(?: aberta)?|encerramento|data da disputa|data do leilão)[\\s\\S]{0,100}?(\\d{2}/\\d{2}/\\d{4})(?:\\s*[-–]\\s*(\\d{1,2}h\\d{2}|\\d{1,2}:\\d{2}))?"
    );
    private static final Pattern REGRA_CONDOMINIO = Pattern.compile(
            "(?is)Condom[ií]nio\\s*:\\s*(.*?)(?=Tributos\\s*:|Im[oó]vel com|Regulariza|$)"
    );
    private static final Pattern REGRA_TRIBUTOS = Pattern.compile(
            "(?is)Tributos\\s*:\\s*(.*?)(?=Im[oó]vel com|Regulariza|$)"
    );
    private static final TypeReference<LinkedHashMap<String, ResultadoGarimpo>> TIPO_ARQUIVO =
            new TypeReference<>() {};

    private final CaixaCsvService caixaCsvService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Value("${findup.caixa.garimpo-file:dados/caixa/garimpo.json}")
    private String arquivoGarimpo;

    public GarimpoService(CaixaCsvService caixaCsvService, ObjectMapper objectMapper) {
        this.caixaCsvService = caixaCsvService;
        this.objectMapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public synchronized List<ResultadoGarimpo> investigar(List<String> numerosImoveis) {
        if (numerosImoveis == null || numerosImoveis.isEmpty()) {
            throw new IllegalArgumentException("Selecione ao menos um imóvel.");
        }

        Map<String, String> numerosUnicos = new LinkedHashMap<>();
        for (String numero : numerosImoveis) {
            if (numero == null || numero.isBlank()) {
                throw new IllegalArgumentException("A seleção contém um número de imóvel inválido.");
            }
            String numeroInformado = numero.trim();
            String chave = normalizarNumero(numeroInformado);
            if (chave.isBlank()) {
                throw new IllegalArgumentException("A seleção contém um número de imóvel inválido.");
            }
            numerosUnicos.putIfAbsent(chave, numeroInformado);
        }
        if (numerosUnicos.size() > LIMITE_IMOVEIS) {
            throw new IllegalArgumentException("O garimpo permite no máximo 10 imóveis por vez.");
        }

        Map<String, ResultadoGarimpo> registros = lerArquivo();
        List<ResultadoGarimpo> resultados = new ArrayList<>();

        for (Map.Entry<String, String> item : numerosUnicos.entrySet()) {
            String chave = item.getKey();
            String numero = item.getValue();
            ResultadoGarimpo anterior = registros.get(chave);
            if (anterior != null && cacheValido(anterior)) {
                resultados.add(anterior);
                continue;
            }

            ResultadoGarimpo resultado = consultarDetalhe(numero);
            registros.put(chave, resultado);
            resultados.add(resultado);
            try {
                salvarArquivo(registros);
            } catch (IOException erro) {
                throw new IllegalStateException("Não foi possível guardar os resultados do garimpo.", erro);
            }
        }
        return resultados;
    }

    private ResultadoGarimpo consultarDetalhe(String numero) {
        String link;
        try {
            link = caixaCsvService.obterLinkAcesso(numero);
        } catch (Exception erro) {
            return resultadoIndisponivel(numero, "", "O imóvel não foi encontrado na base sincronizada.");
        }

        URI uri;
        try {
            uri = URI.create(link);
        } catch (Exception erro) {
            return resultadoIndisponivel(numero, "", "O link do anúncio está inválido.");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"venda-imoveis.caixa.gov.br".equalsIgnoreCase(uri.getHost())) {
            return resultadoIndisponivel(numero, "", "O link não corresponde ao domínio oficial de imóveis da Caixa.");
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "text/html")
                    .GET()
                    .build();
            HttpResponse<String> resposta = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() != 200) {
                return resultadoIndisponivel(numero, link, "A Caixa respondeu com HTTP " + resposta.statusCode() + ".");
            }

            String html = resposta.body();
            String texto = extrairTexto(html);
            String normalizado = normalizarTexto(texto);
            if (normalizado.contains("captcha") || normalizado.contains("radware")
                    || normalizado.contains("bot manager")) {
                return resultadoIndisponivel(numero, link,
                        "A Caixa bloqueou a consulta automática. Nenhuma tentativa de contornar a proteção foi feita.");
            }

            if (!normalizado.contains("numero do imovel")) {
                return resultadoIndisponivel(numero, link,
                        "A resposta da Caixa não contém os dados esperados do imóvel.");
            }

            String dataEvento = extrairDataEvento(texto);
            boolean encerraHoje = dataEvento.startsWith(LocalDate.now(FUSO_BRASILIA)
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            boolean emDisputa = normalizado.contains("em disputa");

            String regraCondominio = extrairRegra(REGRA_CONDOMINIO, texto);
            String regraTributos = extrairRegra(REGRA_TRIBUTOS, texto);
            if (!normalizado.contains("regras para pagamento das despesas")) {
                regraCondominio = "";
                regraTributos = "";
            }

            return new ResultadoGarimpo(
                    numero, "INVESTIGADO", dataEvento, encerraHoje, emDisputa,
                    regraCondominio, classificarRegra(regraCondominio),
                    regraTributos, classificarRegra(regraTributos),
                    OffsetDateTime.now(FUSO_BRASILIA).toString(), link, ""
            );
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            return resultadoIndisponivel(numero, link, "Consulta interrompida.");
        } catch (Exception erro) {
            return resultadoIndisponivel(numero, link,
                    "Não foi possível acessar o detalhe da Caixa nesta tentativa.");
        }
    }

    private static String extrairTexto(String html) {
        String semScripts = html.replaceAll("(?is)<script\\b[^>]*>.*?</script>", " ")
                .replaceAll("(?is)<style\\b[^>]*>.*?</style>", " ")
                .replaceAll("(?i)<br\\s*/?>|</p>|</div>|</li>|</tr>", " ")
                .replaceAll("(?s)<[^>]+>", " ");
        return HtmlUtils.htmlUnescape(semScripts)
                .replace('\u00a0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String extrairDataEvento(String texto) {
        Matcher matcher = DATA_EVENTO.matcher(texto);
        if (!matcher.find()) return "";
        String hora = matcher.group(2) == null ? "" : " - " + matcher.group(2);
        return matcher.group(1) + hora;
    }

    private static String extrairRegra(Pattern padrao, String texto) {
        Matcher matcher = padrao.matcher(texto);
        if (!matcher.find()) return "";
        return matcher.group(1).replaceAll("\\s+", " ").trim();
    }

    private static String classificarRegra(String regra) {
        if (regra == null || regra.isBlank()) return "NÃO IDENTIFICADA";
        String normalizada = normalizarTexto(regra);
        if (normalizada.contains("exceder o limite de 10%")
                || normalizada.contains("valor que exceder")
                || normalizada.contains("exceder 10%")) {
            return "CEF paga o excedente acima de 10% da avaliação";
        }
        if (normalizada.contains("paga integralmente")) {
            return "CEF paga integralmente, conforme a condição do anúncio";
        }
        if (normalizada.contains("responsabilidade do comprador")
                && !normalizada.contains("caixa realizara")
                && !normalizada.contains("caixa paga")) {
            return "Comprador responsável; CEF não informa pagamento";
        }
        return "Conferir regra no anúncio";
    }

    private static String normalizarTexto(String texto) {
        return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String normalizarNumero(String numero) {
        return numero == null ? "" : numero.replaceAll("\\D", "");
    }

    private ResultadoGarimpo resultadoIndisponivel(String numero, String link, String mensagem) {
        return new ResultadoGarimpo(numero, "INDISPONÍVEL", "", false, false,
                "", "NÃO IDENTIFICADA", "", "NÃO IDENTIFICADA",
                OffsetDateTime.now(FUSO_BRASILIA).toString(), link, mensagem);
    }

    private boolean cacheValido(ResultadoGarimpo resultado) {
        if ("INVESTIGADO".equals(resultado.status())) return true;
        try {
            return OffsetDateTime.parse(resultado.consultadoEm())
                    .isAfter(OffsetDateTime.now(FUSO_BRASILIA).minusHours(12));
        } catch (Exception ignored) {
            return false;
        }
    }

    private Map<String, ResultadoGarimpo> lerArquivo() {
        Path caminho = Path.of(arquivoGarimpo).toAbsolutePath().normalize();
        if (!Files.isRegularFile(caminho)) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(caminho.toFile(), TIPO_ARQUIVO);
        } catch (IOException erro) {
            throw new IllegalStateException("O arquivo complementar do garimpo está inválido.", erro);
        }
    }

    private void salvarArquivo(Map<String, ResultadoGarimpo> registros) throws IOException {
        Path caminho = Path.of(arquivoGarimpo).toAbsolutePath().normalize();
        Path diretorio = caminho.getParent();
        if (diretorio != null) Files.createDirectories(diretorio);
        Path temporario = Files.createTempFile(diretorio, "garimpo-", ".tmp");
        try {
            objectMapper.writeValue(temporario.toFile(), registros);
            try {
                Files.move(temporario, caminho, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporario, caminho, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    public record ResultadoGarimpo(
            String numeroImovel,
            String status,
            String dataEvento,
            boolean encerraHoje,
            boolean emDisputa,
            String regraCondominio,
            String classificacaoCondominio,
            String regraTributos,
            String classificacaoTributos,
            String consultadoEm,
            String linkCaixa,
            String mensagem
    ) {}
}