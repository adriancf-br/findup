
package br.com.findup.findup.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.regex.Pattern;

@Service
public class GitHubCsvSyncService {

    private static final Logger log =
            LoggerFactory.getLogger(GitHubCsvSyncService.class);

    private static final Pattern CSV_HISTORICO = Pattern.compile(
            "Lista_imoveis_geral_\\d{8}_\\d{6}(?:_\\d+)?_enriquecido\\.csv",
            Pattern.CASE_INSENSITIVE
    );

    private final ObjectMapper objectMapper;
    private final CaixaCsvService caixaCsvService;
    private final ApplicationEventPublisher eventos;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    @Value("${findup.github.owner:adriancf-br}")
    private String owner;

    @Value("${findup.github.repository:monitor-caixa}")
    private String repository;

    @Value("${findup.github.branch:feature/coordenadas-londrina}")
    private String branch;

    @Value("${findup.github.directory:dados/enriquecido}")
    private String remoteDirectory;

    @Value("${findup.github.cache-dir:dados/caixa/enriquecido}")
    private String cacheDirectory;

    @Value("${GITHUB_TOKEN:}")
    private String token;

    public GitHubCsvSyncService(
            ObjectMapper objectMapper,
            CaixaCsvService caixaCsvService,
            ApplicationEventPublisher eventos) {
        this.objectMapper = objectMapper;
        this.caixaCsvService = caixaCsvService;
        this.eventos = eventos;
    }

    @Scheduled(
            initialDelayString = "${findup.github.initial-delay-ms:1000}",
            fixedDelayString = "${findup.github.sync-interval-ms:14400000}"
    )
    public void sincronizar() {
        if (token == null || token.isBlank()) {
            log.warn("Sincronização GitHub ignorada: variável GITHUB_TOKEN não configurada.");
            return;
        }

        try {
            Path cache = Path.of(cacheDirectory).toAbsolutePath().normalize();
            Files.createDirectories(cache);

            int baixados = 0;
            int pagina = 1;

            while (true) {
                JsonNode arquivos = listarArquivos(pagina);

                if (!arquivos.isArray()) {
                    throw new IOException(
                            "Resposta inesperada ao consultar o histórico no GitHub."
                    );
                }

                for (JsonNode arquivo : arquivos) {
                    String nome = arquivo.path("name").asText("");
                    String tipo = arquivo.path("type").asText("");
                    String downloadUrl = arquivo.path("download_url").asText("");

                    if (!"file".equals(tipo)
                            || !CSV_HISTORICO.matcher(nome).matches()
                            || downloadUrl.isBlank()) {
                        continue;
                    }

                    Path destino = cache.resolve(nome);

                    if (Files.exists(destino)) {
                        continue;
                    }

                    baixarArquivo(downloadUrl, destino);
                    baixados++;
                }

                if (arquivos.size() < 100) {
                    break;
                }

                pagina++;
            }

            log.info(
                    "Sincronização GitHub concluída. Novos CSVs baixados: {}. Cache: {}",
                    baixados,
                    cache
            );

            // Recarrega sempre após concluir a leitura do histórico. Assim,
            // a aplicação passa a usar o CSV mais recente mesmo quando os arquivos
            // já estavam no cache e nenhum download novo foi necessário.
            try {
                caixaCsvService.recarregarDados();
                log.info(
                        "Dados do CaixaCsvService atualizados com o CSV mais recente."
                );
                // Os alertas comparam os imóveis com estrela com a publicação recarregada.
                eventos.publishEvent(new PublicacaoCsvCarregada());
            } catch (IOException e) {
                log.error(
                        "Falha ao atualizar os dados em memória. Dados anteriores preservados.",
                        e
                );
            }

        } catch (Exception e) {
            log.error(
                    "Falha ao sincronizar histórico de CSVs do GitHub. Os arquivos já existentes foram preservados.",
                    e
            );
        }
    }

    private JsonNode listarArquivos(int pagina)
            throws IOException, InterruptedException {

        String url = "https://api.github.com/repos/"
                + owner + "/" + repository
                + "/contents/" + remoteDirectory
                + "?ref=" + branch
                + "&per_page=100&page=" + pagina;

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer " + token)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "FindUp")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "GitHub API retornou HTTP " + response.statusCode()
                            + " ao listar o histórico: " + response.body()
            );
        }

        return objectMapper.readTree(response.body());
    }

    private void baixarArquivo(String url, Path destino)
            throws IOException, InterruptedException {

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(3))
                .header("Authorization", "Bearer " + token)
                .header("User-Agent", "FindUp")
                .GET()
                .build();

        HttpResponse<byte[]> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofByteArray()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "GitHub retornou HTTP " + response.statusCode()
                            + " ao baixar " + destino.getFileName()
            );
        }

        if (response.body().length == 0) {
            throw new IOException(
                    "Arquivo CSV vazio recebido do GitHub: " + destino.getFileName()
            );
        }

        Path temporario = Files.createTempFile(
                destino.getParent(),
                "findup-",
                ".part"
        );

        try {
            Files.write(temporario, response.body());

            try {
                Files.move(
                        temporario,
                        destino,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (IOException e) {
                Files.move(temporario, destino);
            }

        } finally {
            Files.deleteIfExists(temporario);
        }

        log.info(
                "CSV adicionado ao cache: {} ({} bytes)",
                destino.getFileName(),
                response.body().length
        );
    }
}
