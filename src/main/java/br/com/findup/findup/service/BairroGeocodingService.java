package br.com.findup.findup.service;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BairroGeocodingService {

    private final RestClient restClient = RestClient.builder()
            .defaultHeader("User-Agent", "FindUp/1.0")
            .build();
    private final Map<String, Coordenada> cache = new ConcurrentHashMap<>();
    private long ultimaConsulta;

    public Coordenada localizarEndereco(String endereco, String bairro, String cidade, String estado) {
        String chave = (endereco + "|" + bairro + "|" + cidade + "|" + estado).toLowerCase();
        Coordenada existente = cache.get(chave);
        if (existente != null) return existente;

        synchronized (this) {
            existente = cache.get(chave);
            if (existente != null) return existente;
            aguardarIntervalo();
            try {
                List<Map<String, Object>> resultados = restClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .scheme("https").host("nominatim.openstreetmap.org")
                                .path("/search")
                                .queryParam("format", "jsonv2")
                                .queryParam("limit", 1)
                                .queryParam("q", endereco + (bairro == null || bairro.isBlank() ? "" : ", " + bairro) + ", " + cidade + ", " + estado + ", Brasil")
                                .build())
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});
                if (resultados == null || resultados.isEmpty()) return null;
                double latitude = Double.parseDouble(String.valueOf(resultados.get(0).get("lat")));
                double longitude = Double.parseDouble(String.valueOf(resultados.get(0).get("lon")));
                Coordenada coordenada = new Coordenada(latitude, longitude);
                cache.put(chave, coordenada);
                return coordenada;
            } catch (Exception e) {
                return null;
            }
        }
    }

    private void aguardarIntervalo() {
        long espera = 1100 - (System.currentTimeMillis() - ultimaConsulta);
        if (espera > 0) {
            try {
                Thread.sleep(espera);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        ultimaConsulta = System.currentTimeMillis();
    }

    public record Coordenada(double latitude, double longitude) {}
}
