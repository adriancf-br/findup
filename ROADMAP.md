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
> **v1 (0.6.0, estrela com alertas):** histórico de eventos por N° do imóvel para os imóveis **com estrela**
> (tabelas `imovel_snapshot`, `imovel_evento` e `publicacao_csv`), compartilhado entre usuários e consultado em
> "Com estrela" → "Ver histórico". Compara só com a última publicação válida (data nova e ≥ 90% do total anterior).
> Ainda falta estender a todos os imóveis da lista.

- [x] Histórico de eventos (mudanças) por N° do imóvel, para os imóveis com estrela.
- [ ] Avaliar a manutenção de um histórico de eventos por **N° do imóvel**, preservando cada versão observada ao longo das publicações.
- [ ] Permitir reconstruir a evolução dos campos de um imóvel ao longo do tempo.
- [x] Registrar a data/hora da publicação ou coleta que originou cada versão (`origem_csv_data`, `detectado_em`).
- [x] Definir o formato de armazenamento: último estado (snapshot) + eventos de alteração.
- [x] Campos vazios não contam como mudança; diferenças só de espaços, maiúsculas ou acentos são ignoradas.
- [x] Disponibilizar o histórico no FindUp (página Com estrela).

**Diretriz:** comparar sempre com a última publicação válida, e não simplesmente com a última execução do monitor. Preservar os CSVs originais da Caixa sem modificá-los.

### 1.3 Alertas de mudanças
> **v1 (0.6.0):** alertas no app (sino do topo) para imóveis com estrela, por nível: Só urgentes (padrão),
> Todas as mudanças (até 5 por usuário no plano grátis) ou Nenhum. Urgente = lance/disputa, prazo (48h, 24h, 2h)
> e venda encerrada/anúncio retirado; importante = preço, modalidade, pagamento e despesas.

- [ ] Identificar novos imóveis.
- [x] Identificar mudanças de modalidade, incluindo entrada em Venda Direta (imóveis com estrela).
- [x] Identificar alterações de preço, com o desconto recalculado (imóveis com estrela).
- [x] Identificar alterações de situação (disputa, prazo, encerrada) e demais campos relevantes, lendo o anúncio.
- [x] Identificar imóveis que deixaram de aparecer, somente após validação de que a publicação atual é completa.
- [x] Alertas no app (sino com notificações não lidas).
- [ ] **Próximo (v2):** e-mail imediato e resumo diário, push no celular e página "Configurar alertas" por canal
      (o código já tem a interface `CanalNotificacao` e os campos `enviada_email` / `enviada_email_em`).
- [ ] Enviar relatórios/alertas de mudanças relevantes para imóveis sem estrela.

## 2. Geolocalização e mapa

### 2.1 Mapa e agrupamento visual por quantidade
- [ ] Manter o mapa da versão atual restrito a Londrina/PR.
- [x] Exibir círculos de agrupamento em regiões com múltiplos imóveis, com tamanho proporcional à quantidade de imóveis representados.
- [x] Ao aumentar o zoom, desagrupar progressivamente os círculos maiores em agrupamentos menores e, no nível mais próximo, em marcadores individuais dos imóveis.
- [x] Garantir que o número exibido no círculo corresponda à quantidade real de imóveis naquele agrupamento.
- [ ] Evitar sobreposição excessiva de círculos e marcadores, mantendo a leitura do mapa em diferentes níveis de zoom.
- [x] Validar o comportamento do agrupamento em diferentes níveis de zoom e nas regiões com maior concentração de imóveis.

### 2.2 Geolocalização
- [ ] Planejar a expansão da geolocalização para outras cidades.
- [ ] Continuar usando as coordenadas geradas pelo monitor-caixa; o FindUp não deve chamar a API de geocodificação.
- [ ] Melhorar a cobertura dos imóveis sem coordenadas, avaliando causas e estratégias antes de novas chamadas pagas à API.
- [ ] Usar latitude, longitude e status de geolocalização do CSV enriquecido.
- [ ] Ampliar o cache para reaproveitar coordenadas por endereço físico validado (cidade, UF, logradouro e número predial), além do cache atual por ID do imóvel.
- [ ] Manter apartamento, bloco, torre e vaga como complementos do imóvel, sem tratá-los como endereços físicos distintos quando compartilham o mesmo acesso/localização.
- [ ] Registrar a origem e o critério de validação das coordenadas reaproveitadas; não reutilizar quando houver ambiguidade ou divergência de endereço.

### 2.3 Identificação de condomínios e empreendimentos
**Estratégia inicial: aproveitar os nomes que já aparecem na cartografia OpenStreetMap usada no mapa do FindUp, antes de recorrer a novas fontes ou solicitar correções aos usuários.**
- [ ] Investigar se os nomes de condomínios/empreendimentos visíveis no mapa correspondem a objetos nomeados no OpenStreetMap e podem ser obtidos de forma estruturada por coordenadas (por exemplo, consulta aos dados OSM/Overpass).
- [ ] Associar o nome encontrado ao endereço físico e aos imóveis correspondentes, validando proximidade e compatibilidade; não extrair nomes diretamente das imagens dos tiles nem assumir que todo rótulo do mapa é um condomínio.
- [ ] Gravar no CSV enriquecido campos como `NOME_CONDOMINIO`, `CONDOMINIO_STATUS` e `CONDOMINIO_FONTE`, preservando a fonte e o critério de associação.
- [ ] Priorizar nomes encontrados e suficientemente associados; deixar em branco os casos sem evidência ou ambíguos.
- [ ] Exibir o nome do condomínio na tabela e na página de detalhes do imóvel quando disponível.
- [ ] Avaliar a cobertura e a precisão dos resultados em Londrina antes de ampliar a solução.
- [ ] Somente se houver lacunas relevantes ou associações incorretas, avaliar outras fontes (Google Places, cadastros públicos municipais) e, posteriormente, solicitar ajuda dos usuários para correções.
- [ ] Futuramente permitir pesquisa, filtros e análises por condomínio/empreendimento.

### 2.4 Contribuições dos usuários para qualidade dos dados
- [ ] Disponibilizar em cada imóvel uma ação para informar dados incorretos ou incompletos.
- [ ] Permitir reportar localização incorreta, posição do marcador, endereço incorreto, nome de condomínio errado/ausente e outras informações.
- [ ] Permitir sugerir o nome correto do condomínio e, quando útil, incluir comentário ou evidência/link.
- [ ] Associar cada contribuição ao ID do imóvel e ao valor atualmente exibido, preservando o contexto do relato.
- [ ] Criar fluxo de revisão/moderação antes de alterar a base oficial; relatos não devem sobrescrever automaticamente os dados.
- [ ] Registrar status do relato (recebido, em análise, confirmado, rejeitado ou aplicado) e histórico das decisões.
- [ ] Prevenir spam e abuso; avaliar autenticação, limites de envio e mecanismo de contato conforme o risco.
- [ ] Dar retorno ao usuário sobre o andamento da contribuição, quando houver identificação ou conta.
- [ ] Aproveitar contribuições confirmadas para corrigir a base geográfica e de condomínios, beneficiando todas as pesquisas.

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
