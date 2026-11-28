# Checklist de publicação — FindUp

## Escopo desta versão

- [ ] Manter o mapa restrito aos imóveis de Londrina/PR.
- [ ] Confirmar que a pesquisa de Londrina apresenta os imóveis esperados.
- [ ] Validar os marcadores, os agrupamentos por coordenadas e os detalhes dos imóveis.
- [ ] Conferir a contagem de imóveis geolocalizados e daqueles sem coordenadas.
- [ ] Confirmar que o mapa utiliza `Latitude`, `Longitude` e `GEO_STATUS` do CSV enriquecido do `monitor-caixa`, sem chamadas de geocodificação pelo FindUp.
- [ ] Executar o build e validar a aplicação localmente.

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
