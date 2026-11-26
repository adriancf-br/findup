package br.com.findup.findup.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class BairroGeocodingService {

    private static final Pattern NUMERO_ENDERECO =
            Pattern.compile("(?i)(?:\\b(?:n[ºo.]?\\s*)|,\\s*)(\\d+[a-z]?)\\b");

    private final RestClient restClient = RestClient.builder()
            .baseUrl("https://geocode.googleapis.com")
            .build();
    private final String apiKey;
    private final Map<String, Coordenada> cache = new ConcurrentHashMap<>();

    public BairroGeocodingService(@Value("${google.maps.api-key:}") String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public Coordenada localizarEndereco(String endereco, String bairro, String cidade, String estado) {
        String chave = (endereco + "|" + bairro + "|" + cidade + "|" + estado).toLowerCase(Locale.ROOT);
        Coordenada existente = cache.get(chave);
        if (existente != null) return existente;

        if (apiKey.isBlank()) {
            throw new IllegalStateException("A variável GOOGLE_MAPS_API_KEY não está configurada.");
        }

        synchronized (this) {
            existente = cache.get(chave);
            if (existente != null) return existente;
            try {
                String ruaNumero = montarRuaBusca(endereco);
                Map<String, Object> resposta = restClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .path("/v4/geocode/address")
                                .queryParam("address.addressLines", ruaNumero)
                                .queryParam("address.locality", cidade)
                                .queryParam("address.administrativeArea", estado)
                                .queryParam("regionCode", "BR")
                                .queryParam("languageCode", "pt-BR")
                                .build())
                        .header("X-Goog-Api-Key", apiKey)
                        .header("X-Goog-FieldMask",
                                "results.location,results.granularity,results.addressComponents,results.types")
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resposta == null) return null;
                Object resultadosObject = resposta.get("results");
                if (!(resultadosObject instanceof List<?> resultados) || resultados.isEmpty()) return null;
                if (!(resultados.get(0) instanceof Map<?, ?> resultado)) return null;
                if (!validarPrecisao(endereco, resultado)) return null;

                Object locationObject = resultado.get("location");
                if (!(locationObject instanceof Map<?, ?> location)) return null;
                double latitude = Double.parseDouble(String.valueOf(location.get("latitude")));
                double longitude = Double.parseDouble(String.valueOf(location.get("longitude")));
                Coordenada coordenada = new Coordenada(latitude, longitude);
                cache.put(chave, coordenada);
                return coordenada;
            } catch (Exception e) {
                System.err.println("FindUp - erro na geocodificação Google: " + e.getMessage());
                return null;
            }
        }
    }

    private String montarRuaBusca(String endereco) {
        String texto = endereco == null ? "" : endereco.trim();
        Matcher matcher = NUMERO_ENDERECO.matcher(texto);
        if (!matcher.find()) return texto;
        String numero = matcher.group(1);
        String nomeRua = texto.substring(0, matcher.start()).trim()
                .replaceAll("[,;\\s]+$", "");
        return nomeRua + ", " + numero;
    }

    private boolean validarPrecisao(String enderecoInformado, Map<?, ?> resultado) {
        Object tiposObject = resultado.get("types");
        if (!(tiposObject instanceof List<?> tipos) || !tipos.contains("street_address")) return false;

        Object componentesObject = resultado.get("addressComponents");
        if (!(componentesObject instanceof List<?> componentes)) return false;

        boolean possuiVia = false;
        String numeroRetornado = null;
        for (Object componenteObject : componentes) {
            if (!(componenteObject instanceof Map<?, ?> componente)) continue;
            Object tiposComponenteObject = componente.get("types");
            if (!(tiposComponenteObject instanceof List<?> tiposComponente)) continue;
            if (tiposComponente.contains("route")) possuiVia = true;
            if (tiposComponente.contains("street_number")) {
                Object texto = componente.get("longText");
                if (texto == null) texto = componente.get("shortText");
                if (texto != null) numeroRetornado = String.valueOf(texto);
            }
        }
        if (!possuiVia) return false;

        Matcher matcher = NUMERO_ENDERECO.matcher(enderecoInformado == null ? "" : enderecoInformado);
        if (!matcher.find()) return true;
        return numeroRetornado != null
                && normalizarNumero(matcher.group(1)).equals(normalizarNumero(numeroRetornado));
    }

    private String normalizarNumero(String numero) {
        return numero.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    public record Coordenada(double latitude, double longitude) {}
}
