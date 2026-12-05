# FIXES — FindUp

Registro de correções e verificações pendentes identificadas durante o desenvolvimento.

## FIX-001 — Cobertura dos imóveis sem georreferenciamento

**Status:** Implementação visual realizada; validação com próximos CSVs pendente.

### Problema observado
Na conferência anterior do mapa de Londrina:
- 47 imóveis com coordenadas exatas.
- 0 imóveis exibidos por referência aproximada persistida.
- 23 imóveis sem referência geográfica.

### Comportamento implementado
Na branch `feature/mapa-todos-imoveis-pesquisa`:
- Coordenada exata: marcador azul.
- Referência persistida de bairro ou cidade: marcador amarelo.
- Sem coordenada exata nem referência persistida: marcador amarelo no centro de Londrina.
- O popup informa que a localização é aproximada e não representa o endereço real.

### Validação pendente nos próximos CSVs
Comparar os novos resultados com a linha de base acima e registrar:
1. Quantidade total de imóveis.
2. Quantidade com coordenadas exatas.
3. Quantidade com referência de bairro.
4. Quantidade com referência de cidade persistida.
5. Quantidade que depende do fallback no centro de Londrina.
6. Quantidade total representada no mapa.

### Critério para encerrar
- Se novos CSVs reduzirem os imóveis sem referência persistida, registrar a melhoria.
- Se os mesmos imóveis continuarem sem referência nos novos arquivos, investigar e corrigir a rotina de geocodificação/cache.
- Não repetir consultas para coordenadas ou referências já armazenadas.
- O fallback no centro de Londrina é somente visual; não conta como geocodificação bem-sucedida.

### Dependência externa
A Caixa retornou HTTP 403 (Azion) ao GitHub Actions na última tentativa. Enquanto não houver CSV novo, a evolução da geocodificação não pode ser avaliada.
