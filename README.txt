FINDUP Inteligência Imobiliária ========================

1. SOBRE O PROJETO

FindUp é uma aplicação web para pesquisa e análise de imóveis anunciados
pela Caixa Econômica Federal (CEF), com foco em identificar
oportunidades imobiliárias e apoiar decisões de investimento.

2. TECNOLOGIAS

-   Java 21
-   Spring Boot 4.1.2
-   Maven Wrapper
-   Spring Security
-   Spring Data JPA
-   PostgreSQL 18
-   HTML, CSS e JavaScript
-   Git e GitHub

3. AMBIENTE DE DESENVOLVIMENTO

Sistema operacional: Windows 11. IDE: IntelliJ IDEA Community Edition.
Banco de dados: PostgreSQL.

A configuração local utiliza variáveis definidas no arquivo .env. O
arquivo .env contém informações privadas e não deve ser versionado. O
arquivo .env.example deve conter apenas nomes de variáveis e exemplos,
nunca credenciais reais.

4. COMO EXECUTAR

Abra um terminal na pasta raiz do projeto.

Compilar:

    ./mvnw clean compile

Executar:

    ./mvnw spring-boot:run

A aplicação local fica disponível em:

    http://localhost:8080

No Windows CMD ou PowerShell, utilize:

    mvnw.cmd clean compile
    mvnw.cmd spring-boot:run

5. FUNCIONALIDADES E ESTADO ATUAL

Pesquisa de imóveis:
- Consulta de imóveis a partir da lista nacional de imóveis da Caixa.
- Seleção de estado e cidade.
- Filtros por modalidade e tipo de imóvel.
- Filtros adicionais por bairro, financiamento, quartos, vagas, preço,
  avaliação, desconto e área.
- Atualização automática da pesquisa ao selecionar a cidade.
- Tabela com ordenação pelas colunas e paginação.
- Gráficos dinâmicos atualizados conforme os filtros aplicados.
- Indicadores resumidos da pesquisa.

Estrela com alertas (v1, versão 0.6.0):
- Usuários conectados marcam imóveis com estrela (até 10). Cada estrela tem um
  nível de alerta, o "sino": Só urgentes (padrão), Todas as mudanças (até 5
  imóveis no plano grátis) ou Nenhum (só guardar).
- Urgente: novo lance/entrou em disputa, prazo acabando (48h, 24h e 2h antes do
  encerramento), venda encerrada ou anúncio retirado. Importante: preço (com o
  desconto recalculado), modalidade, financiamento e regras de IPTU/condomínio.
  Informativo: avaliação, endereço e outros campos do CSV.
- Duas fontes: a publicação diária (CSV), comparada só quando é válida (data de
  geração nova e pelo menos 90% do total da anterior), e o anúncio de cada
  imóvel, lido periodicamente com limites (máximo por ciclo, pausa entre
  requisições e recuo depois de erros seguidos). Falha de leitura nunca gera
  alerta, e nunca se tenta contornar bloqueio ou captcha da Caixa.
- O histórico de cada imóvel é compartilhado entre os usuários; cada usuário
  recebe no sino do topo só o que o nível dele permite.
- API (exige login; visitante recebe 401): /api/favoritos (GET, POST, PUT,
  PATCH e DELETE /{numero}, GET /{numero}/historico, GET /limites) e
  /api/notificacoes (GET, GET /nao-lidas/total, POST /lidas). Erros no formato
  ProblemDetail (RFC 9457).

Propriedades (application.properties, com os valores padrão):

    findup.estrela.limite=10                       imóveis com estrela por usuário
    findup.alertas.limite-todas=5                  imóveis em "Todas as mudanças"
    findup.alertas.intervalo-pagina-ms=1800000     intervalo da leitura dos anúncios (30 min)
    findup.alertas.atraso-inicial-pagina-ms=120000 espera antes do primeiro ciclo
    findup.alertas.max-por-ciclo=40                anúncios lidos por ciclo
    findup.alertas.pausa-entre-requisicoes-ms=3000 pausa entre anúncios
    findup.alertas.max-erros-seguidos=3            erros que interrompem o ciclo
    findup.alertas.teto-intervalo-ms=14400000      teto do intervalo depois de dobrar (4 h)
    findup.alertas.fracao-minima-publicacao=0.9    publicação válida para comparação

A interface e as funcionalidades devem continuar sendo validadas a cada
etapa de desenvolvimento. Dados ausentes devem ser tratados como nulos,
sem serem confundidos com valores iguais a zero.

6. DADOS DA CAIXA

A fonte de dados são os arquivos CSV disponibilizados pela Caixa
Econômica Federal.

Arquivos usados na análise inicial: - Lista_imoveis_geral.csv -
Lista_imoveis_PR.csv

Os CSVs originais e arquivos temporários devem permanecer fora do Git.

Na coleta de 10/11/2026, os arquivos nacional e do Paraná apresentavam a
mesma data de geração. Os 441 códigos identificados no arquivo do Paraná
também estavam presentes no arquivo nacional daquela coleta.

Essa verificação não comprova qual arquivo é atualizado primeiro em
outras datas.

7. MODELO DE DADOS DO IMÓVEL

A estrutura aprovada para a entidade Imovel prevê:

-   codigoCaixa
-   estado
-   cidade
-   bairro
-   endereco
-   valorVenda
-   valorAvaliacao
-   desconto
-   financiamento
-   modalidade
-   tipoImovel
-   areaTotal
-   areaPrivativa
-   areaTerreno
-   quartos
-   vagas
-   descricao
-   linkCaixa

O identificador interno id permanece como chave primária.

Valores ausentes devem ser representados como nulos, e não como zero. As
áreas informadas pela Caixa são indicativas e devem ser confirmadas
documentalmente antes de decisões definitivas.

8. GIT E VERSIONAMENTO

Repositório remoto: https://github.com/adriancf-br/findup

Branch principal: main.

O desenvolvimento é realizado diretamente na branch main. Não criar
branches adicionais para as etapas atuais do projeto.

Versões registradas:

-   v0.1.0 — marco inicial do projeto, registrado no commit
    62b673e6b5e537753c4fd2108b7a4766a15866d1.
-   v0.2.0 — conclusão da segunda tela, com filtros, tabela, paginação e
    gráficos dinâmicos, registrada no commit
    6d0cab91cac1659adde1da25609de342f4cb9b10.

As tags são referências permanentes a commits específicos. Uma nova
versão deve ser marcada somente após a conclusão e validação da etapa
correspondente.

Observação sobre a comparação entre versões: as tags v0.1.0 e v0.2.0
apontam para históricos Git sem ancestral comum. Por esse motivo, o
GitHub não consegue apresentar uma comparação cronológica completa
entre elas. A comparação visual pode exibir diferenças pontuais de
arquivos, mas não deve ser interpretada como o conjunto de todas as
alterações realizadas entre as versões.

Antes de cada commit:
-   Verificar os arquivos modificados.
-   Confirmar que .env e credenciais não serão incluídos.
-   Não versionar CSVs originais nem arquivos temporários.
-   Executar a compilação e os testes disponíveis.

9. SEGURANÇA

-   Nunca versionar o arquivo .env.
-   Não publicar senhas, tokens, chaves OAuth ou credenciais do banco.
-   Utilizar variáveis de ambiente para configurações privadas.
-   Revisar permissões e endpoints antes de disponibilizar a aplicação.
-   Antes da produção, revisar e rotacionar credenciais de
    desenvolvimento.
-   Configurar armazenamento seguro de segredos no ambiente de produção.

10. PRÓXIMAS ETAPAS

1.  Implementar a leitura e importação confiável dos CSVs da Caixa.
2.  Persistir os imóveis no PostgreSQL.
3.  Implementar filtros e consultas com dados persistidos.
4.  Implementar o mapa por bairro.
5.  Ampliar a interação entre gráficos e tabela.
6.  Revisar segurança, autenticação e autorização.
7.  Preparar testes e novas versões estáveis.

11. PRINCÍPIO DE DESENVOLVIMENTO

Trabalhar uma etapa por vez. Corrigir problemas identificados antes de
avançar. Preservar funcionalidades existentes e validar cada alteração
por compilação e testes apropriados.

Este README deve ser atualizado quando decisões, funcionalidades ou
tecnologias do projeto forem alteradas.
