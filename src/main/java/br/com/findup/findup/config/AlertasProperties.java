package br.com.findup.findup.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propriedades findup.alertas.* (estrela com alertas).
 *
 * @param intervaloPaginaMs          intervalo entre ciclos de consulta das páginas
 * @param atrasoInicialPaginaMs      espera antes do primeiro ciclo depois de subir a aplicação
 * @param maxPorCiclo                máximo de anúncios lidos por ciclo
 * @param pausaEntreRequisicoesMs    pausa entre um anúncio e outro
 * @param maxErrosSeguidos           erros seguidos (ex.: 403) que interrompem o ciclo
 * @param tetoIntervaloMs            maior intervalo depois de dobrar a cada ciclo interrompido
 * @param limiteTodas                imóveis por usuário com o sino em "Todas as mudanças"
 * @param fracaoMinimaPublicacao     total mínimo da publicação nova em relação à anterior para ser válida
 */
@ConfigurationProperties(prefix = "findup.alertas")
public record AlertasProperties(
        @DefaultValue("1800000") long intervaloPaginaMs,
        @DefaultValue("120000") long atrasoInicialPaginaMs,
        @DefaultValue("40") int maxPorCiclo,
        @DefaultValue("3000") long pausaEntreRequisicoesMs,
        @DefaultValue("3") int maxErrosSeguidos,
        @DefaultValue("14400000") long tetoIntervaloMs,
        @DefaultValue("5") int limiteTodas,
        @DefaultValue("0.9") double fracaoMinimaPublicacao
) {}
