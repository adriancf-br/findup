package br.com.findup.findup.service;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MapaReferenciaService {

    private final RestClient restClient = RestClient.builder()
            .defaultHeader("User-Agent", "FindUp/1.0 (mapa de imóveis)")
            .build();

    private final Map<String, Referencia> cache = new ConcurrentHashMap<>();
    private long ultimaConsulta;

    public Referencia localizar(String bairro, String cidade, String estado) {
        String bairroLimpo = limpar(bairro);
        String cidadeLimpa = limpar(cidade);
        String estadoLimpo = limpar(estado);
        if (cidadeLimpa.isBlank() || estadoLimpo.isBlank()) return null;

        if (!bairroLimpo.isBlank()) {
            Referencia referenciaBairro = consultar(
                    "bairro|" + chave(bairroLimpo, cidadeLimpa, estadoLimpo),
                    bairroLimpo + ", " + cidadeLimpa + ", " + estadoLimpo + ", Brasil",
                    "BAIRRO", bairroLimpo);
            if (referenciaBairro != null) return referenciaBairro;
        }

        return consultar(
                "cidade|" + chave(cidadeLimpa, estadoLimpo),
                cidadeLimpa + ", " + estadoLimpo + ", Brasil",
                "CIDADE", cidadeLimpa);
    }

    private Referencia consultar(String chave, String consulta, String nivel, String nomeReferencia) {
        Referencia existente = cache.get(chave);
        if (existente != null) return existente;

        synchronized (this) {
            existente = cache.get(chave);
            if (existente != null) return existente;
            aguardarIntervalo();
            try {
                List<Map<String, Object>> resultados = restClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .scheme("https")
                                .host("nominatim.openstreetmap.org")
                                .path("/search")
                                .queryParam("format", "jsonv2")
                                .queryParam("limit", 1)
                                .queryParam("addressdetails", 1)
                                .queryParam("q", consulta)
                                .build())
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resultados == null || resultados.isEmpty()) return null;
                Map<String, Object> resultado = resultados.get(0);
                if ("BAIRRO".equals(nivel)) {
                    String tipoEndereco = String.valueOf(resultado.getOrDefault("addresstype", ""));
                    if (!List.of("neighbourhood", "suburb", "quarter", "city_district", "borough").contains(tipoEndereco)) return null;
                }
                double latitude = Double.parseDouble(String.valueOf(resultado.get("lat")));
                double longitude = Double.parseDouble(String.valueOf(resultado.get("lon")));
                Referencia referencia = new Referencia(latitude, longitude, nivel, nomeReferencia);
                cache.put(chave, referencia);
                return referencia;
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
                return;
            }
        }
        ultimaConsulta = System.currentTimeMillis();
    }

    private static String chave(String... partes) {
        return String.join("|", partes).toLowerCase(Locale.ROOT);
    }

    private static String limpar(String valor) {
        return valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
    }

    public record Referencia(double latitude, double longitude, String nivel, String referencia) {}
}
