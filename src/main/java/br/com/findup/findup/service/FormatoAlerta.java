package br.com.findup.findup.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatação e normalização de textos compartilhadas pelos comparadores de alertas. */
final class FormatoAlerta {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private FormatoAlerta() {
    }

    /** Texto sem diferenças só de formatação: espaços, maiúsculas/minúsculas e acentos. */
    static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    static boolean textoMudou(String anterior, String atual) {
        String a = normalizar(anterior);
        String b = normalizar(atual);
        // Dado ausente de um lado não é mudança: pode ser só falha de leitura.
        return !a.isEmpty() && !b.isEmpty() && !a.equals(b);
    }

    static boolean valorMudou(BigDecimal anterior, BigDecimal atual) {
        return anterior != null && atual != null && anterior.compareTo(atual) != 0;
    }

    static String moeda(BigDecimal valor) {
        if (valor == null) return null;
        NumberFormat formato = NumberFormat.getCurrencyInstance(PT_BR);
        return formato.format(valor).replace(' ', ' ');
    }

    /** Preço com o desconto sobre a avaliação, ex.: "R$ 140.000,00 (40% de desconto)". */
    static String precoComDesconto(BigDecimal preco, BigDecimal avaliacao) {
        String texto = moeda(preco);
        if (texto == null || avaliacao == null || avaliacao.signum() <= 0) return texto;
        BigDecimal desconto = BigDecimal.ONE.subtract(preco.divide(avaliacao, 6, RoundingMode.HALF_UP))
                .multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP);
        return texto + " (" + desconto.toPlainString() + "% de desconto)";
    }

    static String data(LocalDate data) {
        return data == null ? null : data.format(DATA);
    }

    static String dataHora(LocalDateTime dataHora) {
        return dataHora == null ? null : dataHora.format(DATA_HORA);
    }

    static String despesas(String classificacao) {
        if (classificacao == null) return null;
        return switch (classificacao) {
            case AnuncioCaixaParser.DESPESAS_CEF_QUITA -> "CEF quita IPTU e condomínio";
            case AnuncioCaixaParser.DESPESAS_ATE_10 -> "Comprador paga até 10%";
            case AnuncioCaixaParser.DESPESAS_CEF_NAO_PAGA -> "CEF não paga IPTU e condomínio";
            default -> null;
        };
    }
}
