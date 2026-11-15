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

Autenticação: - Cadastro de usuários. - Login com e-mail e senha. -
Autenticação com Google OAuth 2.0. - Proteção de rotas com Spring
Security.

Pesquisa: - A página inicial está sendo reorganizada como área pública
de pesquisa. - Filtros previstos: estado, cidade, modalidade e tipo de
imóvel. - Filtros adicionais: preço mínimo e máximo, desconto mínimo,
financiamento, quartos, vagas e área. - Resultados em tabela, com
ordenação pelos cabeçalhos e paginação.

Análises visuais previstas: - Preços: distribuição por faixa de preço. -
Descontos: distribuição por faixa de desconto. - Número de quartos:
gráfico de distribuição. - Localização: mapa de imóveis por bairro.

IMPORTANTE: A interface está em desenvolvimento. Filtros, tabela,
gráficos e mapa ainda precisam ser conectados aos dados reais. Não
apresentar espaços reservados ou exemplos como se fossem dados efetivos.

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

Branch principal: master Branch de desenvolvimento: develop Versão
inicial registrada: v0.1.0

Novas funcionalidades devem ser desenvolvidas na branch develop. A
branch master deve permanecer como referência das versões estáveis.

Antes de cada commit: - Verificar os arquivos modificados. - Confirmar
que .env e credenciais não serão incluídos. - Não versionar CSVs
originais nem arquivos temporários. - Executar a compilação e os testes
disponíveis.

9. SEGURANÇA

-   Nunca versionar o arquivo .env.
-   Não publicar senhas, tokens, chaves OAuth ou credenciais do banco.
-   Utilizar variáveis de ambiente para configurações privadas.
-   Revisar permissões e endpoints antes de disponibilizar a aplicação.
-   Antes da produção, revisar e rotacionar credenciais de
    desenvolvimento.
-   Configurar armazenamento seguro de segredos no ambiente de produção.

10. PRÓXIMAS ETAPAS

1.  Concluir e validar a interface pública de pesquisa.

2.  Implementar a leitura e importação confiável dos CSVs da Caixa.

3.  Persistir os imóveis no PostgreSQL.

4.  Implementar filtros e consultas.

5.  Implementar ordenação e paginação reais.

6.  Construir gráficos com os dados efetivamente consultados.

7.  Implementar o mapa por bairro.

8.  Implementar ampliação dos gráficos e interação com a tabela.

9.  Revisar segurança, autenticação e autorização.

10. Preparar testes e uma versão estável.

11. PRINCÍPIO DE DESENVOLVIMENTO

Trabalhar uma etapa por vez. Corrigir problemas identificados antes de
avançar. Preservar funcionalidades existentes e validar cada alteração
por compilação e testes apropriados.

Este README deve ser atualizado quando decisões, funcionalidades ou
tecnologias do projeto forem alteradas.
