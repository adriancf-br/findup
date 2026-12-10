package br.com.findup.findup.service;

import br.com.findup.findup.entity.OrigemEvento;
import br.com.findup.findup.entity.TipoEvento;

/**
 * Mudança encontrada por um comparador, antes de virar {@code ImovelEvento}.
 * Os valores já vêm prontos para leitura ("R$ 150.000,00 (35% de desconto)").
 */
public record MudancaDetectada(
        TipoEvento tipo,
        String campo,
        String valorAnterior,
        String valorNovo,
        OrigemEvento origem,
        String chaveDeduplicacao
) {}
