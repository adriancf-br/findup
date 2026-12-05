# Backlog — FindUp

Este arquivo concentra tarefas futuras, melhorias e correções ainda não implementadas no FindUp.

## Planejado

### Localização aproximada por município

- [ ] Consumir a base nacional `dados/geocodificacao/referencias_cidades.csv`, produzida pelo Monitor Caixa.
- [ ] Definir o mecanismo de entrega/atualização dessa base entre os dois projetos.
- [ ] Identificar o município pela combinação UF + cidade, com normalização consistente.
- [ ] Para imóveis sem coordenadas exatas, utilizar a coordenada de referência do município.
- [ ] Exibir esses imóveis com marcador amarelo, separado dos marcadores azuis de localização exata.
- [ ] Agrupar no marcador do município os imóveis sem coordenadas exatas correspondentes àquela cidade.
- [ ] Informar no popup que a posição é uma referência aproximada do município e não o endereço real do imóvel.
- [ ] Se não houver referência cadastrada para o município, apresentar o imóvel em uma condição claramente identificada como localização indisponível, sem inventar coordenadas.

## Melhorias futuras

- [ ] Evoluir a localização aproximada por município para localização por bairro, consumindo uma futura base de referências de bairros.
- [ ] Manter a prioridade: coordenada exata do imóvel; referência do bairro; referência do município.

## Critérios de conclusão

- [ ] Os imóveis com coordenadas exatas continuam sendo exibidos normalmente em azul.
- [ ] Os imóveis sem coordenadas exatas são exibidos em amarelo quando existe referência geográfica válida.
- [ ] A posição aproximada nunca é apresentada como endereço preciso.
- [ ] A ausência de referência não provoca perda ou ocultação silenciosa do imóvel.
