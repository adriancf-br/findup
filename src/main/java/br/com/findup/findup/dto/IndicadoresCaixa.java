package br.com.findup.findup.dto;

import java.math.BigDecimal;

public record IndicadoresCaixa(
        long totalImoveis,
        long imoveisAte150Mil,
        BigDecimal percentualAte150Mil,
        BigDecimal maiorDesconto,
        long vendaDiretaOnline,
        long cidades,
        long estados,
        String dataPublicacao,
        String dataCaptura
) {}
