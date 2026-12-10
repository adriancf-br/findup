package br.com.findup.findup.service;

import br.com.findup.findup.dto.ResumoImovelCaixa;
import br.com.findup.findup.service.AnuncioCaixaParser.DadosAnuncio;
import br.com.findup.findup.service.AnuncioCaixaParser.Lances;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consulta a página de detalhe da Caixa dos imóveis selecionados (até 10 por vez)
 * e guarda o resultado em um arquivo local por alguns minutos.
 */
@Service
public class GarimpoService {

    private static final int LIMITE_IMOVEIS = 10;
    private static final Duration VALIDADE_CACHE = Duration.ofMinutes(15);
    private static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final String HOST_CAIXA = "venda-imoveis.caixa.gov.br";
    private static final URI URI_LANCES = URI.create("https://" + HOST_CAIXA + "/sistema/venda-online/carregaLances.asp");
    private static final TypeReference<LinkedHashMap<String, ResultadoGarimpo>> TIPO_ARQUIVO =
            new TypeReference<>() {};

    private final CaixaCsvService caixaCsvService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Value("${findup.caixa.garimpo-file:dados/caixa/garimpo.json}")
    private String arquivoGarimpo;

    public GarimpoService(CaixaCsvService caixaCsvService, ObjectMapper objectMapper) {
        this.caixaCsvService = caixaCsvService;
        this.objectMapper = objectMapper.copy()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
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
            String chave = normalizarNumero(numero);
            if (chave.isBlank()) {
                throw new IllegalArgumentException("A seleção contém um número de imóvel inválido.");
            }
            numerosUnicos.putIfAbsent(chave, numero.trim());
        }
        if (numerosUnicos.size() > LIMITE_IMOVEIS) {
            throw new IllegalArgumentException("A consulta permite no máximo 10 imóveis por vez.");
        }

        Map<String, ResumoImovelCaixa> resumos;
        try {
            resumos = caixaCsvService.buscarResumos(numerosUnicos.keySet());
        } catch (IOException erro) {
            throw new IllegalStateException("Não foi possível ler a base de imóveis da Caixa.", erro);
        }

        Map<String, ResultadoGarimpo> registros = lerArquivo();
        List<ResultadoGarimpo> resultados = new ArrayList<>();
        boolean alterado = false;

        for (Map.Entry<String, String> item : numerosUnicos.entrySet()) {
            String chave = item.getKey();
            ResultadoGarimpo anterior = registros.get(chave);
            if (anterior != null && cacheValido(anterior)) {
                resultados.add(anterior);
                continue;
            }
            ResultadoGarimpo resultado = consultarDetalhe(item.getValue(), resumos.get(chave));
            registros.put(chave, resultado);
            resultados.add(resultado);
            alterado = true;
        }

        if (alterado) {
            try {
                salvarArquivo(registros);
            } catch (IOException erro) {
                throw new IllegalStateException("Não foi possível guardar os resultados da consulta.", erro);
            }
        }
        return resultados;
    }

    private ResultadoGarimpo consultarDetalhe(String numero, ResumoImovelCaixa resumo) {
        if (resumo == null) {
            return indisponivel(numero, null, "", "O imóvel não está na lista atual da Caixa.");
        }
        LeituraAnuncio leitura = lerAnuncio(numero, resumo);
        if (leitura.resultado() != LeituraAnuncio.Resultado.LIDO) {
            return indisponivel(numero, resumo, leitura.link(), leitura.mensagem());
        }
        DadosAnuncio dados = leitura.dados();
        Lances lances = leitura.lances();
        return new ResultadoGarimpo(
                numero, "INVESTIGADO",
                resumo.uf(), resumo.cidade(), resumo.bairro(), leitura.link(),
                dados.encerrada() ? "ENCERRADA" : "DISPONIVEL", dados.encerradaEm(),
                dados.modalidade() != null ? dados.modalidade() : resumo.modalidade(),
                dados.etapaLeilao(),
                dados.dataEncerramento() == null ? null : dados.dataEncerramento().toString(),
                lances.quantidade(), lances.ultimo(),
                dados.preco() != null ? dados.preco() : resumo.preco(),
                dados.averbacao(),
                dados.aceitaFgts(), dados.aceitaFinanciamento(),
                dados.despesas(), dados.regraCondominio(), dados.regraTributos(),
                OffsetDateTime.now(FUSO_BRASILIA).toString(), "",
                AnuncioCaixaParser.nomeDoImovel(dados.titulo(), resumo.cidade()), resumo.endereco(),
                dados.gravame(), dados.gravameTexto());
    }

    /**
     * Lê agora o anúncio de um imóvel, sem o cache de 15 minutos da consulta em tempo real.
     * Usado pela consulta periódica dos alertas, que tem os próprios limites (pausa e máximo por ciclo).
     */
    public LeituraAnuncio lerAnuncioSemCache(String numeroImovel) {
        String numero = normalizarNumero(numeroImovel);
        ResumoImovelCaixa resumo;
        try {
            resumo = caixaCsvService.buscarResumos(List.of(numero)).get(numero);
        } catch (IOException erro) {
            return LeituraAnuncio.falha("", "Não foi possível ler a base de imóveis da Caixa.");
        }
        if (resumo == null) {
            // Ausência na lista é tratada pela comparação do CSV, que confere se a publicação é válida.
            return LeituraAnuncio.falha("", "O imóvel não está na lista atual da Caixa.");
        }
        return lerAnuncio(numero, resumo);
    }

    /** Uma leitura do anúncio: a mesma extração para a consulta em tempo real e para os alertas. */
    private LeituraAnuncio lerAnuncio(String numero, ResumoImovelCaixa resumo) {
        String link = resumo.linkAcesso();
        URI uri;
        try {
            uri = URI.create(link);
        } catch (Exception erro) {
            return LeituraAnuncio.falha("", "O link do anúncio está inválido.");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !HOST_CAIXA.equalsIgnoreCase(uri.getHost())) {
            return LeituraAnuncio.falha("", "O link não corresponde ao domínio oficial de imóveis da Caixa.");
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
                return LeituraAnuncio.falha(link, "A Caixa respondeu com HTTP " + resposta.statusCode() + ".");
            }

            LocalDateTime agora = LocalDateTime.now(FUSO_BRASILIA);
            DadosAnuncio dados = AnuncioCaixaParser.ler(resposta.body(), agora);
            if (dados.bloqueada()) {
                return LeituraAnuncio.falha(link,
                        "A Caixa bloqueou a consulta automática. Nenhuma tentativa de contornar a proteção foi feita.");
            }
            if (dados.retirado()) {
                return new LeituraAnuncio(LeituraAnuncio.Resultado.RETIRADO, link, dados, Lances.DESCONHECIDO,
                        "O anúncio não está mais disponível no site da Caixa.");
            }
            if (!dados.paginaValida()) {
                // Página em formato inesperado: falha de leitura, não "imóvel retirado".
                return LeituraAnuncio.falha(link, "O anúncio não está mais disponível no site da Caixa.");
            }

            Lances lances = Lances.DESCONHECIDO;
            if (dados.vendaOnline() && !dados.encerrada()) {
                lances = consultarLances(normalizarNumero(numero));
            }
            return new LeituraAnuncio(LeituraAnuncio.Resultado.LIDO, link, dados, lances, "");
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            return LeituraAnuncio.falha(link, "Consulta interrompida.");
        } catch (Exception erro) {
            return LeituraAnuncio.falha(link, "Não foi possível acessar o anúncio da Caixa nesta tentativa.");
        }
    }

    private Lances consultarLances(String numero) {
        try {
            String corpo = "p_hdnProposta=&p_hdnImovel=" + URLEncoder.encode(numero, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI_LANCES)
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo))
                    .build();
            HttpResponse<String> resposta = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return resposta.statusCode() == 200 ? AnuncioCaixaParser.lerLances(resposta.body()) : Lances.DESCONHECIDO;
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            return Lances.DESCONHECIDO;
        } catch (Exception erro) {
            return Lances.DESCONHECIDO;
        }
    }

    public static String normalizarNumero(String numero) {
        return numero == null ? "" : numero.replaceAll("\\D", "");
    }

    private ResultadoGarimpo indisponivel(String numero, ResumoImovelCaixa resumo, String link, String mensagem) {
        return new ResultadoGarimpo(numero, "INDISPONIVEL",
                resumo == null ? null : resumo.uf(), resumo == null ? null : resumo.cidade(),
                resumo == null ? null : resumo.bairro(), link,
                null, null, resumo == null ? null : resumo.modalidade(), null, null, null, null,
                resumo == null ? null : resumo.preco(), null, false, false,
                AnuncioCaixaParser.DESPESAS_NAO_IDENTIFICADA, "", "",
                OffsetDateTime.now(FUSO_BRASILIA).toString(), mensagem,
                null, resumo == null ? null : resumo.endereco(), null, null);
    }

    private boolean cacheValido(ResultadoGarimpo resultado) {
        if (resultado.endereco() == null) {
            return false; // registro gravado antes de existirem nome e endereço
        }
        try {
            return OffsetDateTime.parse(resultado.consultadoEm())
                    .isAfter(OffsetDateTime.now(FUSO_BRASILIA).minus(VALIDADE_CACHE));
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
            // Arquivo de cache corrompido ou de outro formato: recomeça sem ele.
            return new LinkedHashMap<>();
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

    /**
     * Resultado de uma leitura do anúncio.
     * LIDO: página lida (dados e lances preenchidos); RETIRADO: a Caixa informa que o imóvel não está mais
     * disponível para venda; FALHA: 403, bloqueio, timeout ou HTML diferente (nunca vira alerta).
     */
    public record LeituraAnuncio(Resultado resultado, String link, DadosAnuncio dados, Lances lances, String mensagem) {
        public enum Resultado { LIDO, RETIRADO, FALHA }

        static LeituraAnuncio falha(String link, String mensagem) {
            return new LeituraAnuncio(Resultado.FALHA, link, null, Lances.DESCONHECIDO, mensagem);
        }
    }

    /**
     * Resultado da consulta ao anúncio.
     *
     * @param status           INVESTIGADO ou INDISPONIVEL
     * @param situacao         DISPONIVEL ou ENCERRADA (nulo quando indisponível)
     * @param modalidade       como aparece no anúncio: Compra Direta, Venda Online, Leilão SFI, Licitação Aberta
     * @param etapaLeilao      1 ou 2 quando for leilão (próxima etapa)
     * @param dataEncerramento data e hora locais (America/Sao_Paulo) do fim do relógio ou do próximo leilão
     * @param lances           quantidade de lances (Venda Online); nulo quando não se aplica ou não foi possível ler
     * @param despesas         CEF_QUITA, COMPRADOR_ATE_10, CEF_NAO_PAGA ou NAO_IDENTIFICADA (IPTU e condomínio)
     * @param gravame          true quando o anúncio informa gravame/penhora/indisponibilidade na matrícula;
     *                         nulo quando não foi lido (indisponível ou consulta anterior a este campo)
     * @param gravameTexto     texto completo da linha do anúncio
     */
    public record ResultadoGarimpo(
            String numeroImovel,
            String status,
            String uf,
            String cidade,
            String bairro,
            String linkCaixa,
            String situacao,
            String encerradaEm,
            String modalidade,
            Integer etapaLeilao,
            String dataEncerramento,
            Integer lances,
            BigDecimal ultimoLance,
            BigDecimal preco,
            String averbacao,
            boolean aceitaFgts,
            boolean aceitaFinanciamento,
            String despesas,
            String regraCondominio,
            String regraTributos,
            String consultadoEm,
            String mensagem,
            String nomeImovel,
            String endereco,
            Boolean gravame,
            String gravameTexto
    ) {}
}
