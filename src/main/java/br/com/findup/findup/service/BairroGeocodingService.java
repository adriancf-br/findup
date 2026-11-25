package br.com.findup.findup.service;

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
            .defaultHeader("User-Agent", "FindUp/1.0")
            .build();
    private final Map<String, Coordenada> cache = new ConcurrentHashMap<>();
    private long ultimaConsulta;

    public Coordenada localizarEndereco(String endereco, String bairro, String cidade, String estado) {
        String chave = (endereco + "|" + bairro + "|" + cidade + "|" + estado).toLowerCase(Locale.ROOT);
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
                                .queryParam("street", montarRuaBusca(endereco))
                                .queryParam("city", cidade)
                                .queryParam("state", estado)
                                .queryParam("country", "Brazil")
                                .queryParam("format", "jsonv2")
                                .queryParam("addressdetails", 1)
                                .queryParam("limit", 1)
                                .build())
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});
                if (resultados == null || resultados.isEmpty()) return null;

                Map<String, Object> resultado = resultados.get(0);
                if (!validarPrecisao(endereco, resultado)) return null;

                double latitude = Double.parseDouble(String.valueOf(resultado.get("lat")));
                double longitude = Double.parseDouble(String.valueOf(resultado.get("lon")));
                Coordenada coordenada = new Coordenada(latitude, longitude);
                cache.put(chave, coordenada);
                return coordenada;
            } catch (Exception e) {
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
        // O Nominatim espera o logradouro e o número juntos no campo street.
        // Os complementos (apartamento, bloco, vaga, quadra e lote) são descartados.
        return nomeRua + ", " + numero;
    }

    private boolean validarPrecisao(String enderecoInformado, Map<String, Object> resultado) {
        Object addressObject = resultado.get("address");
        if (!(addressObject instanceof Map<?, ?> address)) return false;

        boolean possuiVia = address.containsKey("road")
                || address.containsKey("pedestrian")
                || address.containsKey("residential")
                || address.containsKey("street")
                || address.containsKey("living_street")
                || address.containsKey("highway");
        if (!possuiVia) return false;

        Matcher matcher = NUMERO_ENDERECO.matcher(enderecoInformado == null ? "" : enderecoInformado);
        if (!matcher.find()) return true;

        String numeroInformado = normalizarNumero(matcher.group(1));
        Object numeroRetornado = address.get("house_number");
        if (numeroRetornado == null) return false;

        return numeroInformado.equals(normalizarNumero(String.valueOf(numeroRetornado)));
    }

    private String normalizarNumero(String numero) {
        return numero.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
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
