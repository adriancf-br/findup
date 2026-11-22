package br.com.findup.findup.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumoDashboard(
        String dataPublicacao,
        long totalImoveis,
        List<DistribuicaoIndicador> faixasPreco,
        List<DistribuicaoIndicador> faixasDesconto,
        List<DistribuicaoIndicador> modalidades,
        List<DistribuicaoIndicador> regioes,
        List<DistribuicaoIndicador> tipos
) {
    public record DistribuicaoIndicador(String nome, long quantidade, BigDecimal percentual) {}
}
