package br.com.findup.findup.service;

import br.com.findup.findup.entity.OrigemEvento;
import br.com.findup.findup.entity.TipoEvento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Compara o estado de um imóvel em duas publicações diárias válidas da Caixa.
 * Classe pura (sem Spring): quem decide se a publicação é válida é o {@code AlertaCsvService}.
 */
public final class ComparadorCsv {

    /**
     * Estado de um imóvel na publicação diária.
     *
     * @param presente false quando o imóvel não está na publicação (os demais campos guardam o último valor visto)
     */
    public record EstadoCsv(
            boolean presente,
            BigDecimal preco,
            BigDecimal valorAvaliacao,
            String modalidade,
            String financiamento,
            String endereco
    ) {
        public static EstadoCsv ausente(EstadoCsv ultimoVisto) {
            return ultimoVisto == null
                    ? new EstadoCsv(false, null, null, null, null, null)
                    : new EstadoCsv(false, ultimoVisto.preco, ultimoVisto.valorAvaliacao, ultimoVisto.modalidade,
                    ultimoVisto.financiamento, ultimoVisto.endereco);
        }
    }

    private ComparadorCsv() {
    }

    /**
     * @param anterior    estado salvo no snapshot; null na primeira observação (não gera evento)
     * @param atual       estado na publicação nova
     * @param dataGeracao data de geração da publicação nova (entra na chave de deduplicação)
     */
    public static List<MudancaDetectada> comparar(String numero, EstadoCsv anterior, EstadoCsv atual,
                                                  LocalDate dataGeracao) {
        List<MudancaDetectada> mudancas = new ArrayList<>();
        if (anterior == null || atual == null) return mudancas;

        if (!atual.presente()) {
            if (anterior.presente()) {
                mudancas.add(mudanca(numero, TipoEvento.ENCERRADA, "publicacao",
                        "Na publicação diária", "Fora da publicação de " + FormatoAlerta.data(dataGeracao), dataGeracao));
            }
            return mudancas;
        }
        if (!anterior.presente()) {
            return mudancas; // voltou à lista: o snapshot é atualizado, sem alerta
        }

        if (FormatoAlerta.valorMudou(anterior.preco(), atual.preco())) {
            mudancas.add(mudanca(numero, TipoEvento.PRECO, "preco",
                    FormatoAlerta.precoComDesconto(anterior.preco(), anterior.valorAvaliacao()),
                    FormatoAlerta.precoComDesconto(atual.preco(), atual.valorAvaliacao()), dataGeracao));
        }
        if (FormatoAlerta.textoMudou(anterior.modalidade(), atual.modalidade())) {
            mudancas.add(mudanca(numero, TipoEvento.MODALIDADE, "modalidade",
                    anterior.modalidade(), atual.modalidade(), dataGeracao));
        }
        if (FormatoAlerta.textoMudou(anterior.financiamento(), atual.financiamento())) {
            mudancas.add(mudanca(numero, TipoEvento.PAGAMENTO, "financiamento",
                    anterior.financiamento(), atual.financiamento(), dataGeracao));
        }
        if (FormatoAlerta.valorMudou(anterior.valorAvaliacao(), atual.valorAvaliacao())) {
            mudancas.add(mudanca(numero, TipoEvento.OUTRO, "valorAvaliacao",
                    FormatoAlerta.moeda(anterior.valorAvaliacao()), FormatoAlerta.moeda(atual.valorAvaliacao()),
                    dataGeracao));
        }
        if (FormatoAlerta.textoMudou(anterior.endereco(), atual.endereco())) {
            mudancas.add(mudanca(numero, TipoEvento.OUTRO, "endereco",
                    anterior.endereco(), atual.endereco(), dataGeracao));
        }
        return mudancas;
    }

    private static MudancaDetectada mudanca(String numero, TipoEvento tipo, String campo, String anterior,
                                            String novo, LocalDate dataGeracao) {
        String chave = String.join("|", numero, tipo.name(), campo, "CSV", String.valueOf(dataGeracao));
        return new MudancaDetectada(tipo, campo, anterior, novo, OrigemEvento.CSV, chave);
    }
}
