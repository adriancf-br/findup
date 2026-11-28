# Roadmap — FindUp

Este documento reúne funcionalidades planejadas, decisões de produto e melhorias a desenvolver. Os itens abaixo são planejamento; não significam que já estejam implementados.

## 1. Dados da Caixa e histórico dos imóveis

### 1.1 Enriquecimento do CSV com mudanças entre publicações
- [ ] Comparar cada publicação válida da Caixa com a publicação válida anterior.
- [ ] Identificar cada imóvel pela chave primária **N° do imóvel**.
- [ ] Detectar e registrar quais campos mudaram em cada imóvel (por exemplo: preço, modalidade, situação, endereço e demais campos divulgados pela Caixa).
- [ ] Registrar valor anterior, valor novo, data da publicação anterior e data da publicação atual.
- [ ] Gerar um resumo das alterações por imóvel e por execução/publicação.
- [ ] Diferenciar imóvel novo, imóvel com dados alterados, imóvel sem alteração e imóvel ausente na publicação atual.
- [ ] Não interpretar ausência em uma publicação como remoção definitiva sem validar se a publicação está completa e válida.

### 1.2 Histórico completo por imóvel
- [ ] Avaliar a manutenção de um histórico de eventos por **N° do imóvel**, preservando cada versão observada ao longo das publicações.
- [ ] Permitir reconstruir a evolução dos campos de um imóvel ao longo do tempo.
- [ ] Registrar a data/hora da publicação ou coleta que originou cada versão.
- [ ] Definir o formato de armazenamento (histórico de versões, eventos de alteração ou combinação dos dois).
- [ ] Definir como tratar campos vazios, mudanças de formatação e correções da própria Caixa.
- [ ] Disponibilizar o histórico para consulta futura no FindUp.

**Diretriz:** comparar sempre com a última publicação válida, e não simplesmente com a última execução do monitor. Preservar os CSVs originais da Caixa sem modificá-los.

### 1.3 Alertas de mudanças
- [ ] Identificar novos imóveis.
- [ ] Identificar mudanças de modalidade, incluindo entrada em Venda Direta.
- [ ] Identificar alterações de preço.
- [ ] Identificar alterações de situação e demais campos relevantes.
- [ ] Identificar imóveis que deixaram de aparecer, somente após validação de que a publicação atual é completa.
- [ ] Enviar relatórios/alertas de mudanças relevantes.

## 2. Geolocalização e mapa

### 2.1 Mapa e agrupamento visual por quantidade
- [ ] Manter o mapa da versão atual restrito a Londrina/PR.
- [ ] Exibir círculos de agrupamento em regiões com múltiplos imóveis, com tamanho proporcional à quantidade de imóveis representados.
- [ ] Ao aumentar o zoom, desagrupar progressivamente os círculos maiores em agrupamentos menores e, no nível mais próximo, em marcadores individuais dos imóveis.
- [ ] Garantir que o número exibido no círculo corresponda à quantidade real de imóveis naquele agrupamento.
- [ ] Evitar sobreposição excessiva de círculos e marcadores, mantendo a leitura do mapa em diferentes níveis de zoom.
- [ ] Validar o comportamento do agrupamento em diferentes níveis de zoom e nas regiões com maior concentração de imóveis.

### 2.2 Geolocalização
- [ ] Planejar a expansão da geolocalização para outras cidades.
- [ ] Continuar usando as coordenadas geradas pelo monitor-caixa; o FindUp não deve chamar a API de geocodificação.
- [ ] Melhorar a cobertura dos imóveis sem coordenadas, avaliando causas e estratégias antes de novas chamadas pagas à API.
- [ ] Usar latitude, longitude e status de geolocalização do CSV enriquecido.

## 3. Pesquisa, filtros e painel
- [ ] Painel analítico abaixo dos filtros Estado e Cidade.
- [ ] Filtros dinâmicos de Estado e Cidade carregados a partir do CSV mais recente disponível.
- [ ] API GET /api/caixa/estados.
- [ ] API GET /api/caixa/cidades?estado=PR.
- [ ] Manter campos do painel analítico editáveis.
- [ ] Carregar os filtros a partir dos dados já disponíveis, sem provocar novo download da Caixa.

## 4. Conta e funcionalidades do usuário
- [ ] Implementar autenticação com Google.
- [ ] Manter a consulta e a pesquisa de imóveis públicas.
- [ ] Exigir autenticação para salvar pesquisas.
- [ ] Implementar o recurso de salvar pesquisas.

## 5. Análise e acompanhamento de oportunidades
- [ ] Análise detalhada individual dos imóveis.
- [ ] Acompanhamento de oportunidades e lances.

## 6. Qualidade e manutenção dos dados
- [ ] Revisar e corrigir problemas de leitura/estrutura do CSV da Caixa (anotação associada à branch fix/csv-caixa).
- [ ] Manter os arquivos originais da Caixa imutáveis.
- [ ] Documentar validações de integridade e critérios para considerar uma publicação válida.

## 7. Diretrizes de produto e desenvolvimento
- Preservar o layout aprovado; evitar alterações visuais sem necessidade funcional.
- Desenvolver e testar funcionalidades isoladamente antes de integrá-las à main.
- Distinguir funcionalidades planejadas de funcionalidades implementadas e validadas.
- Não publicar dependências de branches temporárias: antes da publicação, confirmar que os dados necessários estão na branch estável do repositório de origem e ajustar a configuração do FindUp.

## 8. Próximas definições para o histórico
Antes de implementar o histórico de alterações, decidir:
1. Quais campos da Caixa devem gerar eventos de alteração.
2. Se o histórico será armazenado em CSV, banco de dados ou ambos.
3. Como identificar uma publicação completa e válida.
4. Como representar alterações múltiplas do mesmo imóvel entre publicações.
5. Como exibir a linha do tempo no FindUp.
