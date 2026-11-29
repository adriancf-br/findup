# Verificação do mapa nos próximos CSVs

## Objetivo
Acompanhar se os próximos arquivos da Caixa passam a fornecer coordenadas exatas ou referências aproximadas para os imóveis de Londrina, ou se será necessário corrigir o processo de geocodificação.

## Regra atual de exibição
- Coordenada exata: marcador azul.
- Referência persistida do bairro: marcador amarelo no centro de referência do bairro.
- Referência persistida da cidade: marcador amarelo no centro de referência da cidade.
- Sem coordenadas nem referência: em Londrina, marcador amarelo no centro de Londrina, com aviso explícito de localização aproximada.

O marcador no centro da cidade é apenas uma referência visual. Não representa o endereço real do imóvel.

## Linha de base anterior à alteração
Na conferência anterior do mapa de Londrina:
- 47 imóveis com coordenadas exatas.
- 0 imóveis exibidos por referência aproximada.
- 23 imóveis sem referência geográfica.

Esses números são a linha de base histórica e devem ser comparados com os próximos CSVs.

## Conferência em cada novo CSV
Registrar:
1. Data de geração do CSV e quantidade total de imóveis.
2. Quantidade com coordenadas exatas.
3. Quantidade com referência de bairro.
4. Quantidade com referência de cidade persistida.
5. Quantidade sem referência persistida, agora representada no centro de Londrina.
6. Quantidade total de imóveis visíveis no mapa.

## Critério para decidir se precisa corrigir
- Se os próximos CSVs reduzirem a quantidade sem referência persistida e aumentarem as coordenadas exatas ou referências de bairro/cidade, a geocodificação está melhorando.
- Se os mesmos imóveis continuarem sem referência persistida em arquivos novos, investigar e corrigir a rotina de geocodificação/cache.
- Não repetir consultas para coordenadas ou referências que já estejam armazenadas.
- Não considerar o marcador no centro de Londrina como geocodificação bem-sucedida: ele é apenas fallback de visualização.

## Observação
A falha HTTP 403/Azion no download da Caixa deve ser tratada separadamente. Sem CSV novo, não há nova amostra para avaliar a evolução da geocodificação.
