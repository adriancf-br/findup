package br.com.findup.findup.dto;

import java.math.BigDecimal;

/** Identificação de um imóvel no CSV da Caixa, usada por detalhes e favoritos. */
public record ResumoImovelCaixa(
        String numeroImovel,
        String uf,
        String cidade,
        String bairro,
        String endereco,
        BigDecimal preco,
        BigDecimal valorAvaliacao,
        BigDecimal desconto,
        String modalidade,
        String tipoImovel,
        String linkAcesso,
        String financiamento
) {
}
