# Backlog — FindUp

Este arquivo registra funcionalidades futuras, melhorias e correções ainda não implementadas.

## Versão 0.3.0-SNAPSHOT — Planejamento

### Prioridade 1 — Evolução da localização no mapa

- [ ] Integrar a base nacional `dados/geocodificacao/referencias_cidades.csv`, produzida pelo Monitor Caixa.
- [ ] Definir como a base de referências será disponibilizada e atualizada entre o Monitor Caixa e o FindUp.
- [ ] Identificar municípios pela combinação UF + cidade, com normalização consistente.
- [ ] Exibir imóveis sem coordenadas exatas usando a referência geográfica do município, quando disponível.
- [ ] Diferenciar visualmente coordenadas exatas (marcadores azuis) e referências aproximadas (marcadores amarelos).
- [ ] Agrupar no marcador do município os imóveis sem coordenadas exatas correspondentes.
- [ ] Informar claramente no mapa que a posição é aproximada e não representa o endereço real do imóvel.
- [ ] Quando não houver referência válida, indicar localização indisponível sem inventar coordenadas ou ocultar o imóvel.

### Prioridade 2 — Preparação para referências por bairro

- [ ] Evoluir a localização aproximada por município para referência por bairro, quando houver uma base confiável.
- [ ] Aplicar a seguinte ordem de preferência: coordenada exata do imóvel; referência do bairro; referência do município.
- [ ] Manter explícita a precisão da localização apresentada ao usuário.

### Critérios de conclusão

- [ ] Imóveis com coordenadas exatas continuam identificados em azul.
- [ ] Imóveis sem coordenadas exatas usam marcador amarelo apenas quando existe referência geográfica válida.
- [ ] O mapa e os popups distinguem claramente localização exata e aproximada.
- [ ] A ausência de referência não provoca perda ou ocultação silenciosa do imóvel.
- [ ] A base geográfica pode ser atualizada sem edição manual do código da aplicação.

## Ideias futuras — ainda sem priorização

Novas propostas serão registradas aqui antes de entrarem no escopo de uma versão.
