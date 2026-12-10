# Checklist de publicação — FindUp

## Escopo desta versão

- [x] Manter o mapa restrito aos imóveis de Londrina/PR.
- [x] Confirmar que a pesquisa de Londrina apresenta os imóveis esperados.
- [x] Exibir círculos de agrupamento em regiões com múltiplos imóveis, com tamanho proporcional à quantidade de imóveis representados.
- [x] Ao aumentar o zoom, verificar o desagrupamento progressivo dos círculos em agrupamentos menores e, no nível mais próximo, em marcadores individuais.
- [x] Conferir se a contagem exibida em cada círculo corresponde à quantidade real de imóveis agrupados.
- [x] Validar o comportamento em diferentes níveis de zoom e nas regiões com maior concentração de imóveis.
- [x] Validar os marcadores individuais, os agrupamentos e os detalhes dos imóveis.
- [x] Conferir a contagem de imóveis geolocalizados e daqueles sem coordenadas.
- [ ] Confirmar que o mapa utiliza `Latitude`, `Longitude` e `GEO_STATUS` do CSV enriquecido do `monitor-caixa`, sem chamadas de geocodificação pelo FindUp.
- [ ] Executar o build e validar a aplicação localmente.
- [ ] Validar que todos os imóveis sem coordenadas exatas aparecem com marcador amarelo: referência de bairro/cidade ou, em último caso, centro de Londrina.
- [ ] Conferir se os popups deixam explícito quando a posição é apenas aproximada e não representa o endereço real.
- [ ] Comparar os próximos CSVs com a linha de base da geocodificação (47 exatos, 0 aproximados persistidos e 23 sem referência na conferência anterior); decidir se é necessário corrigir o processo.

## Estrela com alertas (v1, 0.6.0): validação manual antes do PR

- [ ] `mvnw.cmd clean verify` passa (migração V3 aplicada e validada no PostgreSQL local).
- [ ] Logado, marcar 3 imóveis com estrela na Publicação diária e conferir que aparecem em "Com estrela" com "Só urgentes (padrão)".
- [ ] Passar o mouse na estrela: textos "Marcar com estrela: guarda o imóvel..." e "Com estrela: você é avisado...".
- [ ] Trocar um imóvel para "Todas as mudanças" (aparece "N de 5 imóveis no plano grátis") e tentar passar do limite de 5 (mensagem do 409).
- [ ] Simular uma mudança: editar `imovel_snapshot` (ex.: `UPDATE imovel_snapshot SET preco = preco + 1000, origem_csv_data = origem_csv_data - 1` e apagar a linha da publicação atual em `publicacao_csv`; ou `SET lances = 0` para disputa) e reiniciar/aguardar o ciclo.
- [ ] Conferir o evento em "Ver histórico" e a notificação no sino, respeitando o nível (preço só aparece para "Todas as mudanças").
- [ ] Clicar numa notificação: marca como lida e abre "Com estrela" com o histórico do imóvel aberto; "Marcar todas como lidas" zera o badge.
- [ ] Deslogado: a estrela pede login, o sino não aparece e a API responde 401.
- [ ] Conferir no log que a leitura dos anúncios respeita a pausa e o máximo por ciclo, e que um 403 não gera alerta.

## Obrigatório antes do PR do FindUp para `main`

**Não integrar o FindUp à `main` enquanto esta seção não estiver concluída.**

- [ ] Confirmar que as alterações do `monitor-caixa` foram incorporadas à branch `main`.
- [ ] Confirmar que os CSVs enriquecidos estão disponíveis na branch `main`, no diretório `dados/enriquecido`.
- [ ] Alterar a configuração do FindUp `findup.github.branch` de `feature/coordenadas-londrina` para `main`.
- [ ] Conferir se `findup.github.directory` continua apontando para `dados/enriquecido`.
- [ ] Validar que o FindUp consegue baixar e ler o CSV enriquecido a partir da `main` do `monitor-caixa`.
- [ ] Revalidar a pesquisa e o mapa de Londrina após a alteração.
- [ ] Somente então abrir/integrar o PR do FindUp para `main` e publicar a versão.

## Configuração atual durante o desenvolvimento

Enquanto o `monitor-caixa` ainda não tiver sido integrado à `main`, manter:

```properties
findup.github.branch=feature/coordenadas-londrina
findup.github.directory=dados/enriquecido
```

Após a confirmação da integração do `monitor-caixa` à `main`, alterar para:

```properties
findup.github.branch=main
findup.github.directory=dados/enriquecido
```

## Regra

A branch de desenvolvimento do `monitor-caixa` não deve permanecer como dependência da versão publicada do FindUp. A troca para `main` é uma etapa obrigatória da publicação, condicionada à presença dos arquivos enriquecidos nessa branch.
