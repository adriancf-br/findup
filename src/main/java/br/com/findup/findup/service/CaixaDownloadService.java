
package br.com.findup.findup.service;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class CaixaDownloadService {

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public byte[] baixarArquivo(String estado)
            throws IOException, InterruptedException {

        if (estado == null || !estado.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("Estado inválido.");
        }

        String url = "https://venda-imoveis.caixa.gov.br/listaweb/Lista_imoveis_"
                + estado + ".csv";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "Mozilla/5.0")
                .header("Accept", "text/csv,text/plain,*/*")
                .GET()
                .build();

        HttpResponse<byte[]> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofByteArray()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Erro no download da Caixa. HTTP "
                            + response.statusCode()
                            + " - URL: " + response.uri()
            );
        }

        if (response.body() == null || response.body().length == 0) {
            throw new IOException("A Caixa retornou um arquivo vazio.");
        }

        return response.body();
    }
}
