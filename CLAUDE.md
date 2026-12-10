# FindUp — orientações para o Claude

## Objetivo do projeto e do autor

O FindUp ajuda corretores e investidores a encontrar oportunidades nos imóveis à venda pela Caixa
(lista nacional em CSV + leitura do anúncio de cada imóvel). Vai ficar público e funcional.

O objetivo principal do autor (Adrian) é **se atualizar nas tecnologias atuais para voltar ao mercado
de trabalho em TI**. Ele tem graduação e mestrado em Ciência da Computação e já desenvolveu sistemas,
mas ficou cerca de 15 anos afastado da área. Por isso:

- Sempre que houver um jeito mais atual ou mais profissional de fazer algo, diga, explique por quê e
  mostre como o mercado faz hoje. Prefira aplicar a melhoria no próprio FindUp a só descrevê-la.
- Explique as decisões técnicas em poucas linhas (o "porquê"), sem tratar o autor como iniciante.
- Conhecimento do Claude tem data de corte: para versões, bibliotecas e tendências recentes, pesquise antes de afirmar.
- O repositório no GitHub é também o portfólio do autor: commits, README e testes contam.

## Stack

- Java 21, Spring Boot 4.1 (webmvc, security, oauth2-client com Google, data-jpa), Maven Wrapper.
- PostgreSQL (local e Neon em produção). Esquema versionado com **Flyway** em
  `src/main/resources/db/migration` (`V<n>__descricao.sql`); o Hibernate só valida (`ddl-auto=validate`).
- Frontend: HTML/CSS/JS sem framework em `src/main/resources/static`
  (`pesquisa.html`, `tempo-real.html`, `com-estrela.html`; menu comum em `menu-lateral.js/.css`;
  funções compartilhadas em `acesso-findup.js`, `anuncio-findup.js`, `estrela-findup.js/.css`, `paginas-findup.css`).
- Deploy: Docker no Render (`render.yaml`). CI: GitHub Actions em `.github/workflows/build.yml`.

## Como rodar

- Credenciais em `.env` na raiz (modelo em `.env.example`; nunca versionar `.env`):
  `FINDUP_DB_PASSWORD`, `FINDUP_GOOGLE_CLIENT_ID`, `FINDUP_GOOGLE_CLIENT_SECRET`, `GITHUB_TOKEN`.
- Windows: `mvnw.cmd spring-boot:run` (app em http://localhost:8080) e `mvnw.cmd clean test`.
- Os CSVs da Caixa são sincronizados do repositório privado `monitor-caixa` para `dados/caixa/enriquecido`
  (pasta `dados/` fora do git).

## Convenções

- Código, nomes, mensagens e interface em **português** (classes, métodos, variáveis e textos).
- Commits pequenos, no imperativo, em português ("Adicionar favoritos para usuários conectados").
- Branches `feature/<assunto>`; merge na `main` por pull request (o CI roda no PR).
- Records para DTOs; regras de leitura que não dependem do Spring ficam em classes puras e testáveis
  (ex.: `AnuncioCaixaParser`).
- Testes com JUnit 5 em `src/test/java`, espelhando o pacote da classe testada.

## Vocabulário e rotas (usar em menu, títulos e botões)

- **Publicação diária** (`/pesquisa`): a lista da Caixa em CSV, gerada uma vez por dia. Título
  "Publicação diária da Caixa de <data de geração> · N imóveis". Ícone de calendário no menu.
- **Tempo real** / "Consulta em tempo real" (`/tempo-real`): lê agora, um a um, o anúncio de cada imóvel
  selecionado no site da Caixa. Botão "Consultar em tempo real →". No menu, mostra a contagem de
  selecionados e fica desabilitado sem seleção. A URL leva os números na ordem da tabela e o Nº de cada um
  (`?imoveis=...&linhas=...&origem=pesquisa|com-estrela`).
- **Com estrela** (`/com-estrela`): imóveis marcados com estrela (na API e no banco o nome continua
  "favorito": `/api/favoritos`, tabela `favoritos`). Ícone de estrela no menu.
- **Alertas da estrela** ("sino"): cada estrela tem `nivel_alerta` `URGENTES` (padrão, "Só urgentes"), `TODAS`
  ("Todas as mudanças", até `findup.alertas.limite-todas`) ou `NENHUM` ("Nenhum: só guardar"). Urgente = lance,
  prazo (48h/24h/2h), venda encerrada ou anúncio retirado. Detecção em classes puras (`ComparadorCsv`,
  `ComparadorPagina`); histórico compartilhado em `imovel_evento`; notificações em `notificacao` (sino do topo,
  `alertas-findup.js/.css`). Falha de leitura nunca gera evento; CSV só é comparado se a publicação for válida.
- Rotas antigas `/detalhes` e `/favoritos` redirecionam para as novas, mantendo a query string.
- Início de linha no padrão Gmail nas três tabelas: **Nº** (cinza; na Publicação diária é a posição com os
  filtros e a ordenação atuais, contínua entre páginas, e a mesma aparece no Tempo real), caixa de seleção
  (até 10) e **estrela** (amarela preenchida quando marcada, contorno cinza quando não). A lógica da estrela
  fica em `estrela-findup.js`. O nome do imóvel (ou o bairro, na Publicação diária) é o link para o anúncio,
  em nova aba e sem seta.

## Domínio: anúncio da Caixa (detalhe-imovel.asp)

- Título do imóvel em `<h5 ...> NOME <input`; quando não há nome a Caixa usa "CIDADE - BAIRRO".
- Venda Online/Compra Direta: `strLista: ("1@@" + "dd/MM/yyyy HH:mm:ss" + "||" + ...)`; data preenchida =
  Venda Online (fim do relógio); vazia = Compra Direta (sem prazo).
- Leilão/Licitação: título `<b>Leilão SFI</b>` / `<b>Licitação Aberta</b>` e linhas "Data do 1º Leilão - dd/MM/yyyy - 10h00".
- Lances: POST `venda-online/carregaLances.asp` (`p_hdnImovel`); "Não há dados." = sem lances.
- Imóvel vendido/retirado: "O imóvel que você procura não está mais disponível para venda."
- Gravame: linha "Imóvel com gravame/penhora/indisponibilidade averbada na matrícula..." nas regras do anúncio
  (coluna "Gravame / penhora": "Consta" ou "Não consta").
- A Caixa usa proteção contra robôs: a leitura é limitada a 10 imóveis por pedido, guardada por 15 minutos
  e **nunca** deve tentar contornar bloqueios ou captcha.

## Plano de atualização (em andamento)

1. [x] Commits organizados e branches por funcionalidade.
2. [x] Flyway para o esquema do banco.
3. [ ] Testes de verdade: MockMvc nos controllers, Mockito nos serviços, Testcontainers com PostgreSQL;
       tirar o `-DskipTests` do CI. (Iniciado nos alertas: Mockito, MockMvc com `spring-security-test`.)
4. [ ] API mais profissional: Bean Validation, erros padronizados (`ProblemDetail`), OpenAPI/Swagger.
       (`spring.mvc.problemdetails.enabled=true` já ligado; o front lê `detail`.)
5. [ ] Frontend: começar uma página nova em React + TypeScript + Vite, mantendo as atuais.
6. [ ] Cache do garimpo no banco (ou Caffeine) em vez do arquivo `garimpo.json`.
