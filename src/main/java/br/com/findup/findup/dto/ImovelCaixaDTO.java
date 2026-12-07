package br.com.findup.findup.dto;

import java.math.BigDecimal;

public record ImovelCaixaDTO(
        String numeroImovel,
        String bairro,
        BigDecimal preco,
        BigDecimal valorAvaliacao,
        BigDecimal desconto,
        String financiamento,
        Integer quartos,
        Integer vagas,
        BigDecimal areaPrivativa,
        String linkAcesso,
        String modalidade,
        String tipoImovel,
        String endereco,
        Double latitude,
        Double longitude,
        String geoStatus,
        Double refLatitude,
        Double refLongitude,
        String refNivel,
        String refNome
) {
}
