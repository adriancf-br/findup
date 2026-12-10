package br.com.findup.findup.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import br.com.findup.findup.dto.IndicadoresCaixa;
import br.com.findup.findup.dto.ImovelCaixaDTO;
import br.com.findup.findup.dto.ResumoDashboard;
import java.util.LinkedHashMap;
import java.util.Map;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.HashSet;
import java.util.Set;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import br.com.findup.findup.dto.ResumoImovelCaixa;
import java.util.Collection;

@Service
public class CaixaCsvService {

    private static final Pattern ARQUIVO_HISTORICO = Pattern.compile(
            "Lista_imoveis_geral_(\\d{8})_(\\d{6})(?:_\\d+)?_enriquecido\\.csv",
            Pattern.CASE_INSENSITIVE
    );
    private static final Charset CAIXA_CHARSET = Charset.forName("windows-1252");
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final String COLUNA_IMOVEL = "N° do imóvel";
    private static final String COLUNA_PRECO = "Preço";
    private static final String COLUNA_DESCONTO = "Desconto";
    private static final String COLUNA_MODALIDADE = "Modalidade de venda";
    private static final String COLUNA_BAIRRO = "Bairro";
    private static final String COLUNA_ENDERECO = "Endereço";
    private static final String COLUNA_AVALIACAO = "Valor de avaliação";
    private static final String COLUNA_FINANCIAMENTO = "Financiamento";
    private static final String COLUNA_DESCRICAO = "Descrição";
    private static final String COLUNA_LINK = "Link de acesso";

    private static final Pattern QUARTOS = Pattern.compile("(\\d+)\\s*qto\\(s\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern VAGAS = Pattern.compile("(\\d+)\\s*vaga\\(s\\)\\s+de\\s+garagem", Pattern.CASE_INSENSITIVE);
    private static final Pattern AREA_PRIVATIVA = Pattern.compile("([\\d.,]+)\\s+de\\s+área\\s+privativa", Pattern.CASE_INSENSITIVE);

    @Value("${findup.caixa.historico-dir:../monitor-caixa/dados/enriquecido}")
    private String diretorioHistorico;

    /** Dados carregados uma única vez e reutilizados pelas consultas. */
    private volatile DadosCsv dadosCarregados;

    private Path localizarArquivoMaisRecente() throws IOException {
        Path diretorio = Path.of(diretorioHistorico).toAbsolutePath().normalize();
        if (!Files.isDirectory(diretorio)) {
            throw new IOException("Diretório do histórico da Caixa não encontrado: " + diretorio
                    + ". Configure findup.caixa.historico-dir.");
        }

        try (var arquivos = Files.list(diretorio)) {
            return arquivos
                    .filter(Files::isRegularFile)
                    .filter(p -> ARQUIVO_HISTORICO.matcher(p.getFileName().toString()).matches())
                    .max(Comparator.comparing(p -> p.getFileName().toString()))
                    .orElseThrow(() -> new IOException(
                            "Nenhum CSV nacional no padrão Lista_imoveis_geral_YYYYMMDD_HHMMSS.csv foi encontrado em: " + diretorio));
        }
    }

    private static String extrairDataGeracao(List<List<String>> registros) {
        // A Caixa informa a data de geração na coluna D (índice 3) do CSV.
        for (List<String> linha : registros) {
            if (linha.size() <= 3) {
                continue;
            }

            String valor = limpar(linha.get(3));
            try {
                return LocalDate.parse(valor, FORMATO_DATA).format(FORMATO_DATA);
            } catch (java.time.format.DateTimeParseException ignored) {
                // Continua até encontrar uma data válida na coluna D.
            }
        }
        return "Não informada";
    }

    private DadosCsv carregarCsv() throws IOException {
        Path arquivo = localizarArquivoMaisRecente();
        String conteudo = Files.readString(arquivo, CAIXA_CHARSET);
        if (!conteudo.isEmpty() && conteudo.charAt(0) == '\uFEFF') {
            conteudo = conteudo.substring(1);
        }

        Matcher matcherArquivo = ARQUIVO_HISTORICO.matcher(arquivo.getFileName().toString());
        String dataCaptura = matcherArquivo.matches()
                ? java.time.LocalDateTime.parse(
                        matcherArquivo.group(1) + matcherArquivo.group(2),
                        DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                    .format(FORMATO_DATA_HORA)
                : "Não informada";

        List<List<String>> registros = analisarCsv(conteudo);
        String dataPublicacao = extrairDataGeracao(registros);
        int indiceCabecalho = -1;
        int colunaUf = -1;
        int colunaCidade = -1;
        int colunaImovel = -1;
        int colunaPreco = -1;
        int colunaDesconto = -1;
        int colunaModalidade = -1;
        int colunaBairro = -1;
        int colunaEndereco = -1;
        int colunaAvaliacao = -1;
        int colunaFinanciamento = -1;
        int colunaDescricao = -1;
        int colunaLink = -1;
        int colunaLatitude = -1;
        int colunaLongitude = -1;
        int colunaGeoStatus = -1;
        int colunaRefLatitude = -1;
        int colunaRefLongitude = -1;
        int colunaRefNivel = -1;
        int colunaRefNome = -1;

        for (int i = 0; i < registros.size(); i++) {
            List<String> registro = registros.get(i);
            int uf = indiceColuna(registro, "UF");
            int cidade = indiceColuna(registro, "Cidade");
            int imovel = indiceColuna(registro, COLUNA_IMOVEL);
            int preco = indiceColuna(registro, COLUNA_PRECO);
            int desconto = indiceColuna(registro, COLUNA_DESCONTO);
            int modalidade = indiceColuna(registro, COLUNA_MODALIDADE);
            int bairro = indiceColuna(registro, COLUNA_BAIRRO);
            int endereco = indiceColuna(registro, COLUNA_ENDERECO);
            if (endereco < 0) endereco = indiceColuna(registro, "Endereco");
            int avaliacao = indiceColuna(registro, COLUNA_AVALIACAO);
            int financiamento = indiceColuna(registro, COLUNA_FINANCIAMENTO);
            int descricao = indiceColuna(registro, COLUNA_DESCRICAO);
            int link = indiceColuna(registro, COLUNA_LINK);
            int latitude = indiceColuna(registro, "Latitude");
            int longitude = indiceColuna(registro, "Longitude");
            int geoStatus = indiceColuna(registro, "GEO_STATUS");
            int refLatitude = indiceColuna(registro, "REF_LATITUDE");
            int refLongitude = indiceColuna(registro, "REF_LONGITUDE");
            int refNivel = indiceColuna(registro, "REF_NIVEL");
            int refNome = indiceColuna(registro, "REF_NOME");
            if (uf >= 0 && cidade >= 0 && imovel >= 0 && preco >= 0
                    && desconto >= 0 && modalidade >= 0) {
                indiceCabecalho = i;
                colunaUf = uf;
                colunaCidade = cidade;
                colunaImovel = imovel;
                colunaPreco = preco;
                colunaDesconto = desconto;
                colunaModalidade = modalidade;
                colunaBairro = bairro;
                colunaEndereco = endereco;
                colunaAvaliacao = avaliacao;
                colunaFinanciamento = financiamento;
                colunaDescricao = descricao;
                colunaLink = link;
                colunaLatitude = latitude;
                colunaLongitude = longitude;
                colunaGeoStatus = geoStatus;
                colunaRefLatitude = refLatitude;
                colunaRefLongitude = refLongitude;
                colunaRefNivel = refNivel;
                colunaRefNome = refNome;
                break;
            }
        }

        if (indiceCabecalho < 0) {
            throw new IOException("Cabeçalho com as colunas UF e Cidade não encontrado no arquivo: " + arquivo);
        }
        List<List<String>> registrosImutaveis = registros.stream()
                .map(List::copyOf)
                .toList();
        return new DadosCsv(registrosImutaveis, indiceCabecalho, colunaUf, colunaCidade,
                colunaImovel, colunaPreco, colunaDesconto, colunaModalidade,
                colunaBairro, colunaEndereco, colunaAvaliacao, colunaFinanciamento, colunaDescricao, colunaLink,
                colunaLatitude, colunaLongitude, colunaGeoStatus,
                colunaRefLatitude, colunaRefLongitude, colunaRefNivel, colunaRefNome, dataPublicacao, dataCaptura);
    }

    /**
     * Carrega o CSV na primeira consulta. A inicialização tardia evita impedir
     * a subida da aplicação quando o histórico ainda não estiver disponível.
     */
    private DadosCsv obterDadosCsv() throws IOException {
        DadosCsv dados = dadosCarregados;
        if (dados == null) {
            synchronized (this) {
                dados = dadosCarregados;
                if (dados == null) {
                    dados = carregarCsv();
                    dadosCarregados = dados;
                }
            }
        }
        return dados;
    }

    /**
     * Recarrega o CSV mais recente após a sincronização do histórico.
     * Se a leitura falhar, os dados anteriormente carregados são preservados.
     */
    public synchronized void recarregarDados() throws IOException {
        DadosCsv novosDados = carregarCsv();
        dadosCarregados = novosDados;
    }

    public IndicadoresCaixa obterIndicadores() throws IOException {
        DadosCsv dados = obterDadosCsv();
        long totalImoveis = 0;
        long imoveisAte150Mil = 0;
        long vendaDiretaOnline = 0;
        BigDecimal maiorDesconto = BigDecimal.ZERO;
        Set<String> cidades = new HashSet<>();
        Set<String> estados = new HashSet<>();

        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            int maiorIndice = Math.max(Math.max(dados.colunaImovel, dados.colunaPreco),
                    Math.max(Math.max(dados.colunaDesconto, dados.colunaModalidade),
                            Math.max(dados.colunaUf, dados.colunaCidade)));
            if (colunas.size() <= maiorIndice) continue;

            String numeroImovel = limpar(colunas.get(dados.colunaImovel));
            if (numeroImovel.isBlank()) continue;
            totalImoveis++;

            BigDecimal preco = parseValorBrasileiro(colunas.get(dados.colunaPreco));
            if (preco != null && preco.compareTo(new BigDecimal("150000")) <= 0) {
                imoveisAte150Mil++;
            }

            BigDecimal desconto = parseValorBrasileiro(colunas.get(dados.colunaDesconto));
            if (desconto != null && desconto.compareTo(maiorDesconto) > 0) {
                maiorDesconto = desconto;
            }

            if (limpar(colunas.get(dados.colunaModalidade))
                    .equalsIgnoreCase("Venda Direta Online")) {
                vendaDiretaOnline++;
            }

            String uf = limpar(colunas.get(dados.colunaUf)).toUpperCase(Locale.ROOT);
            String cidade = limpar(colunas.get(dados.colunaCidade));
            if (uf.matches("[A-Z]{2}")) estados.add(uf);
            if (uf.matches("[A-Z]{2}") && !cidade.isBlank()) {
                cidades.add(uf + "|" + cidade.toUpperCase(Locale.ROOT));
            }
        }

        BigDecimal percentual = totalImoveis == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(imoveisAte150Mil)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalImoveis), 2, RoundingMode.HALF_UP);

        return new IndicadoresCaixa(totalImoveis, imoveisAte150Mil, percentual,
                maiorDesconto, vendaDiretaOnline, cidades.size(), estados.size(), dados.dataPublicacao, dados.dataCaptura);
    }



    /** Calcula todas as distribuições a partir da mesma versão validada do CSV. */
    public ResumoDashboard obterResumoDashboard() throws IOException {
        DadosCsv dados = obterDadosCsv();
        Map<String, Long> precos = new LinkedHashMap<>();
        Map<String, Long> descontos = new LinkedHashMap<>();
        Map<String, Long> modalidades = new LinkedHashMap<>();
        Map<String, Long> regioes = new LinkedHashMap<>();
        Map<String, Long> tipos = new LinkedHashMap<>();

        String[] faixasPreco = {"Até R$ 50 mil", "R$ 50–100 mil", "R$ 100–150 mil",
                "R$ 150–200 mil", "R$ 200–300 mil", "R$ 300–500 mil",
                "R$ 500 mil–1 milhão", "Acima de R$ 1 milhão", "Não informado"};
        String[] faixasDesconto = {"Sem desconto", "Até 30%", "30–40%", "40–50%",
                "50–60%", "60–70%", "70–80%", "Acima de 80%", "Não informado"};
        for (String faixa : faixasPreco) precos.put(faixa, 0L);
        for (String faixa : faixasDesconto) descontos.put(faixa, 0L);

        long total = 0;
        int maiorIndice = Math.max(Math.max(dados.colunaImovel, dados.colunaPreco),
                Math.max(Math.max(dados.colunaDesconto, dados.colunaModalidade),
                        Math.max(Math.max(dados.colunaUf, dados.colunaCidade), dados.colunaDescricao)));

        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            if (colunas.size() <= maiorIndice) continue;
            if (limpar(colunas.get(dados.colunaImovel)).isBlank()) continue;
            total++;

            BigDecimal preco = parseValorBrasileiro(colunas.get(dados.colunaPreco));
            incrementar(precos, classificarPreco(preco));

            BigDecimal desconto = parseValorBrasileiro(colunas.get(dados.colunaDesconto));
            incrementar(descontos, classificarDesconto(desconto));

            incrementar(modalidades, valorOuNaoInformado(colunas.get(dados.colunaModalidade)));
            String uf = limpar(colunas.get(dados.colunaUf)).toUpperCase(Locale.ROOT);
            incrementar(regioes, regiaoPorUf(uf));

            String descricao = obterColuna(colunas, dados.colunaDescricao);
            incrementar(tipos, valorOuNaoInformado(extrairTipoImovel(descricao)));
        }

        return new ResumoDashboard(dados.dataPublicacao, total,
                converterDistribuicao(precos, total), converterDistribuicao(descontos, total),
                converterDistribuicao(modalidades, total), converterDistribuicao(regioes, total),
                converterDistribuicao(tipos, total));
    }

    private static void incrementar(Map<String, Long> mapa, String chave) {
        mapa.merge(chave, 1L, Long::sum);
    }

    private static String valorOuNaoInformado(String valor) {
        String texto = limpar(valor);
        return texto.isBlank() ? "Não informado" : texto;
    }

    private static String classificarPreco(BigDecimal valor) {
        if (valor == null) return "Não informado";
        if (valor.compareTo(new BigDecimal("50000")) <= 0) return "Até R$ 50 mil";
        if (valor.compareTo(new BigDecimal("100000")) <= 0) return "R$ 50–100 mil";
        if (valor.compareTo(new BigDecimal("150000")) <= 0) return "R$ 100–150 mil";
        if (valor.compareTo(new BigDecimal("200000")) <= 0) return "R$ 150–200 mil";
        if (valor.compareTo(new BigDecimal("300000")) <= 0) return "R$ 200–300 mil";
        if (valor.compareTo(new BigDecimal("500000")) <= 0) return "R$ 300–500 mil";
        if (valor.compareTo(new BigDecimal("1000000")) <= 0) return "R$ 500 mil–1 milhão";
        return "Acima de R$ 1 milhão";
    }

    private static String classificarDesconto(BigDecimal valor) {
        if (valor == null) return "Não informado";
        if (valor.compareTo(BigDecimal.ZERO) <= 0) return "Sem desconto";
        if (valor.compareTo(new BigDecimal("30")) <= 0) return "Até 30%";
        if (valor.compareTo(new BigDecimal("40")) <= 0) return "30–40%";
        if (valor.compareTo(new BigDecimal("50")) <= 0) return "40–50%";
        if (valor.compareTo(new BigDecimal("60")) <= 0) return "50–60%";
        if (valor.compareTo(new BigDecimal("70")) <= 0) return "60–70%";
        if (valor.compareTo(new BigDecimal("80")) <= 0) return "70–80%";
        return "Acima de 80%";
    }

    private static String regiaoPorUf(String uf) {
        return switch (uf) {
            case "AC", "AP", "AM", "PA", "RO", "RR", "TO" -> "Norte";
            case "AL", "BA", "CE", "MA", "PB", "PE", "PI", "RN", "SE" -> "Nordeste";
            case "DF", "GO", "MT", "MS" -> "Centro-Oeste";
            case "ES", "MG", "RJ", "SP" -> "Sudeste";
            case "PR", "RS", "SC" -> "Sul";
            default -> "Não informado";
        };
    }

    private static List<ResumoDashboard.DistribuicaoIndicador> converterDistribuicao(
            Map<String, Long> contagens, long total) {
        return contagens.entrySet().stream()
                .map(e -> new ResumoDashboard.DistribuicaoIndicador(e.getKey(), e.getValue(),
                        total == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(e.getValue())
                                .multiply(BigDecimal.valueOf(100))
                                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)))
                .toList();
    }

    /** Resolve o link oficial da Caixa usando o identificador presente no CSV. */
    public String obterLinkAcesso(String numeroImovel) throws IOException {
        if (numeroImovel == null || numeroImovel.isBlank()) {
            throw new IllegalArgumentException("Número do imóvel não informado.");
        }
        String solicitado = numeroImovel.replaceAll("\\D", "");
        DadosCsv dados = obterDadosCsv();
        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            String numero = obterColuna(colunas, dados.colunaImovel).replaceAll("\\D", "");
            if (solicitado.equals(numero)) {
                return obterColuna(colunas, dados.colunaLink);
            }
        }
        throw new IllegalArgumentException("Imóvel não encontrado na base atual da Caixa.");
    }

    /** Data de geração e total de imóveis da publicação diária carregada (para validar a comparação dos alertas). */
    public record PublicacaoAtual(LocalDate dataGeracao, int totalImoveis) {}

    public PublicacaoAtual obterPublicacaoAtual() throws IOException {
        DadosCsv dados = obterDadosCsv();
        LocalDate dataGeracao = null;
        try {
            dataGeracao = LocalDate.parse(dados.dataPublicacao, FORMATO_DATA);
        } catch (java.time.format.DateTimeParseException ignorada) {
            // "Não informada": a publicação não serve para comparação.
        }
        int total = 0;
        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            if (!obterColuna(dados.registros.get(i), dados.colunaImovel).replaceAll("\\D", "").isEmpty()) total++;
        }
        return new PublicacaoAtual(dataGeracao, total);
    }

    /**
     * Localiza imóveis pelo número, em qualquer cidade, no CSV mais recente.
     * A chave do mapa é o número sem pontuação; números ausentes da base não aparecem no resultado.
     */
    public Map<String, ResumoImovelCaixa> buscarResumos(Collection<String> numerosImoveis) throws IOException {
        Map<String, ResumoImovelCaixa> encontrados = new LinkedHashMap<>();
        if (numerosImoveis == null || numerosImoveis.isEmpty()) return encontrados;
        Set<String> procurados = new HashSet<>();
        for (String numero : numerosImoveis) {
            if (numero != null) procurados.add(numero.replaceAll("\\D", ""));
        }
        procurados.remove("");
        if (procurados.isEmpty()) return encontrados;

        DadosCsv dados = obterDadosCsv();
        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size() && encontrados.size() < procurados.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            String numero = obterColuna(colunas, dados.colunaImovel).replaceAll("\\D", "");
            if (!procurados.contains(numero) || encontrados.containsKey(numero)) continue;
            String descricao = obterColuna(colunas, dados.colunaDescricao);
            encontrados.put(numero, new ResumoImovelCaixa(
                    obterColuna(colunas, dados.colunaImovel),
                    obterColuna(colunas, dados.colunaUf).toUpperCase(Locale.ROOT),
                    obterColuna(colunas, dados.colunaCidade),
                    obterColuna(colunas, dados.colunaBairro),
                    obterColuna(colunas, dados.colunaEndereco),
                    parseValorBrasileiro(obterColuna(colunas, dados.colunaPreco)),
                    parseValorBrasileiro(obterColuna(colunas, dados.colunaAvaliacao)),
                    parseValorBrasileiro(obterColuna(colunas, dados.colunaDesconto)),
                    obterColuna(colunas, dados.colunaModalidade),
                    extrairTipoImovel(descricao),
                    obterColuna(colunas, dados.colunaLink),
                    obterColuna(colunas, dados.colunaFinanciamento)));
        }
        return encontrados;
    }

    /**
     * Lista os imóveis de uma UF e cidade, usando exclusivamente o CSV nacional da Caixa.
     */
    public List<ImovelCaixaDTO> listarImoveis(String estado, String cidade) throws IOException {
        if (estado == null || !estado.trim().matches("(?i)[A-Z]{2}")) {
            throw new IllegalArgumentException("Estado inválido. Informe uma UF com duas letras.");
        }
        if (cidade == null || cidade.isBlank()) {
            throw new IllegalArgumentException("Cidade não informada.");
        }

        String ufSolicitada = estado.trim().toUpperCase(Locale.ROOT);
        String cidadeSolicitada = cidade.trim();
        DadosCsv dados = obterDadosCsv();
        List<ImovelCaixaDTO> imoveis = new ArrayList<>();

        int maiorIndiceObrigatorio = Math.max(
                Math.max(dados.colunaUf, dados.colunaCidade),
                Math.max(dados.colunaImovel, dados.colunaPreco));

        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            if (colunas.size() <= maiorIndiceObrigatorio) continue;

            String uf = limpar(colunas.get(dados.colunaUf)).toUpperCase(Locale.ROOT);
            String nomeCidade = limpar(colunas.get(dados.colunaCidade));
            if (!ufSolicitada.equals(uf) || !cidadeSolicitada.equalsIgnoreCase(nomeCidade)) continue;

            String descricao = obterColuna(colunas, dados.colunaDescricao);
            imoveis.add(new ImovelCaixaDTO(
                    obterColuna(colunas, dados.colunaImovel),
                    obterColuna(colunas, dados.colunaBairro),
                    parseValorBrasileiro(obterColuna(colunas, dados.colunaPreco)),
                    parseValorBrasileiro(obterColuna(colunas, dados.colunaAvaliacao)),
                    parseValorBrasileiro(obterColuna(colunas, dados.colunaDesconto)),
                    obterColuna(colunas, dados.colunaFinanciamento),
                    extrairInteiro(QUARTOS, descricao),
                    extrairInteiro(VAGAS, descricao),
                    extrairDecimal(AREA_PRIVATIVA, descricao),
                    obterColuna(colunas, dados.colunaLink),
                    obterColuna(colunas, dados.colunaModalidade),
                    extrairTipoImovel(descricao),
                    obterColuna(colunas, dados.colunaEndereco),
                    parseCoordenada(obterColuna(colunas, dados.colunaLatitude)),
                    parseCoordenada(obterColuna(colunas, dados.colunaLongitude)),
                    obterColuna(colunas, dados.colunaGeoStatus),
                    parseCoordenada(obterColuna(colunas, dados.colunaRefLatitude)),
                    parseCoordenada(obterColuna(colunas, dados.colunaRefLongitude)),
                    obterColuna(colunas, dados.colunaRefNivel),
                    obterColuna(colunas, dados.colunaRefNome)
            ));
        }

        return aplicarReferenciasGeograficas(imoveis);
    }

    /**
     * Cria pontos de referência dentro do próprio FindUp usando os imóveis
     * da cidade que já possuem coordenadas precisas no CSV sincronizado.
     * Prioridade: centroide dos imóveis localizados no mesmo bairro; na falta
     * deles, centroide dos imóveis localizados na cidade.
     */
    private static List<ImovelCaixaDTO> aplicarReferenciasGeograficas(List<ImovelCaixaDTO> imoveis) {
        Map<String, AcumuladorCoordenadas> porBairro = new LinkedHashMap<>();
        AcumuladorCoordenadas cidade = new AcumuladorCoordenadas();

        for (ImovelCaixaDTO imovel : imoveis) {
            if (imovel.latitude() == null || imovel.longitude() == null
                    || !"LOCALIZADO".equalsIgnoreCase(imovel.geoStatus())) {
                continue;
            }
            cidade.adicionar(imovel.latitude(), imovel.longitude());
            String bairro = normalizarBairro(imovel.bairro());
            if (!bairro.isBlank()) {
                porBairro.computeIfAbsent(bairro, chave -> new AcumuladorCoordenadas())
                        .adicionar(imovel.latitude(), imovel.longitude());
            }
        }

        List<ImovelCaixaDTO> resultado = new ArrayList<>(imoveis.size());
        for (ImovelCaixaDTO imovel : imoveis) {
            boolean temCoordenadaExata = imovel.latitude() != null && imovel.longitude() != null
                    && "LOCALIZADO".equalsIgnoreCase(imovel.geoStatus());
            boolean jaTemReferencia = imovel.refLatitude() != null && imovel.refLongitude() != null;
            if (temCoordenadaExata || jaTemReferencia) {
                resultado.add(imovel);
                continue;
            }

            String bairro = normalizarBairro(imovel.bairro());
            AcumuladorCoordenadas referenciaBairro = bairro.isBlank() ? null : porBairro.get(bairro);
            if (referenciaBairro != null && referenciaBairro.quantidade > 0) {
                resultado.add(comReferencia(imovel, referenciaBairro, "BAIRRO", imovel.bairro()));
            } else if (cidade.quantidade > 0) {
                resultado.add(comReferencia(imovel, cidade, "CIDADE", "Centro da cidade"));
            } else {
                resultado.add(imovel);
            }
        }
        return List.copyOf(resultado);
    }

    private static ImovelCaixaDTO comReferencia(ImovelCaixaDTO imovel,
                                                 AcumuladorCoordenadas referencia,
                                                 String nivel, String nome) {
        return new ImovelCaixaDTO(
                imovel.numeroImovel(), imovel.bairro(), imovel.preco(), imovel.valorAvaliacao(), imovel.desconto(),
                imovel.financiamento(), imovel.quartos(), imovel.vagas(), imovel.areaPrivativa(),
                imovel.linkAcesso(), imovel.modalidade(), imovel.tipoImovel(), imovel.endereco(),
                imovel.latitude(), imovel.longitude(), imovel.geoStatus(),
                referencia.latitudeMedia(), referencia.longitudeMedia(), nivel, nome
        );
    }


    private static String normalizarBairro(String bairro) {
        if (bairro == null) return "";
        return java.text.Normalizer.normalize(bairro.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
    }

    private static final class AcumuladorCoordenadas {
        private double somaLatitude;
        private double somaLongitude;
        private int quantidade;
        private void adicionar(double latitude, double longitude) {
            somaLatitude += latitude;
            somaLongitude += longitude;
            quantidade++;
        }
        private double latitudeMedia() { return somaLatitude / quantidade; }
        private double longitudeMedia() { return somaLongitude / quantidade; }
    }

    private static Double parseCoordenada(String valor) {
        String texto = limpar(valor);
        if (texto.isBlank()) return null;
        try { return Double.valueOf(texto); }
        catch (NumberFormatException e) { return null; }
    }

    private static String obterColuna(List<String> colunas, int indice) {
        return indice >= 0 && indice < colunas.size() ? limpar(colunas.get(indice)) : "";
    }

    private static String extrairTipoImovel(String descricao) {
        if (descricao == null || descricao.isBlank()) return "";
        int separador = descricao.indexOf(',');
        return (separador >= 0 ? descricao.substring(0, separador) : descricao).trim();
    }

    private static Integer extrairInteiro(Pattern padrao, String texto) {
        Matcher matcher = padrao.matcher(texto == null ? "" : texto);
        if (!matcher.find()) return null;
        try {
            return Integer.valueOf(matcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal extrairDecimal(Pattern padrao, String texto) {
        Matcher matcher = padrao.matcher(texto == null ? "" : texto);
        return matcher.find() ? parseValorBrasileiro(matcher.group(1)) : null;
    }

    private static BigDecimal parseValorBrasileiro(String valor) {
        String texto = limpar(valor).replace("%", "").replace(" ", "");
        if (texto.isBlank()) return null;
        if (texto.contains(",")) {
            texto = texto.replace(".", "").replace(",", ".");
        }
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public List<String> extrairEstados() throws IOException {
        DadosCsv dados = obterDadosCsv();
        TreeSet<String> estados = new TreeSet<>();
        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            if (colunas.size() <= dados.colunaUf) continue;
            String uf = limpar(colunas.get(dados.colunaUf)).toUpperCase(Locale.ROOT);
            if (uf.matches("[A-Z]{2}")) estados.add(uf);
        }
        return List.copyOf(estados);
    }

    public List<String> extrairCidades(String estado) throws IOException {
        if (estado == null || !estado.trim().matches("(?i)[A-Z]{2}")) {
            throw new IllegalArgumentException("Estado inválido. Informe uma UF com duas letras.");
        }
        String ufSolicitada = estado.trim().toUpperCase(Locale.ROOT);
        DadosCsv dados = obterDadosCsv();
        TreeSet<String> cidades = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (int i = dados.indiceCabecalho + 1; i < dados.registros.size(); i++) {
            List<String> colunas = dados.registros.get(i);
            if (colunas.size() <= Math.max(dados.colunaUf, dados.colunaCidade)) continue;
            String uf = limpar(colunas.get(dados.colunaUf)).toUpperCase(Locale.ROOT);
            String cidade = limpar(colunas.get(dados.colunaCidade));
            if (ufSolicitada.equals(uf) && !cidade.isBlank()) cidades.add(cidade);
        }
        return List.copyOf(cidades);
    }

    private static int indiceColuna(List<String> cabecalho, String nome) {
        for (int i = 0; i < cabecalho.size(); i++) {
            if (limpar(cabecalho.get(i)).equalsIgnoreCase(nome)) return i;
        }
        return -1;
    }

    private static String limpar(String valor) {
        return valor == null ? "" : valor.replace("\uFEFF", "").trim();
    }

    /** Parser compatível com CSV delimitado por ponto e vírgula, aspas escapadas e quebras de linha entre aspas. */
    static List<List<String>> analisarCsv(String conteudo) throws IOException {
        List<List<String>> registros = new ArrayList<>();
        List<String> registro = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean dentroAspas = false;

        for (int i = 0; i < conteudo.length(); i++) {
            char atual = conteudo.charAt(i);
            if (atual == '"') {
                if (dentroAspas && i + 1 < conteudo.length() && conteudo.charAt(i + 1) == '"') {
                    campo.append('"');
                    i++;
                } else {
                    dentroAspas = !dentroAspas;
                }
            } else if (atual == ';' && !dentroAspas) {
                registro.add(campo.toString());
                campo.setLength(0);
            } else if ((atual == '\n' || atual == '\r') && !dentroAspas) {
                if (atual == '\r' && i + 1 < conteudo.length() && conteudo.charAt(i + 1) == '\n') i++;
                registro.add(campo.toString());
                campo.setLength(0);
                if (!(registro.size() == 1 && registro.get(0).isEmpty())) registros.add(registro);
                registro = new ArrayList<>();
            } else {
                campo.append(atual);
            }
        }
        if (dentroAspas) throw new IOException("CSV inválido: campo iniciado por aspas não foi fechado.");
        if (campo.length() > 0 || !registro.isEmpty()) {
            registro.add(campo.toString());
            registros.add(registro);
        }
        return registros;
    }

    private record DadosCsv(List<List<String>> registros, int indiceCabecalho,
                            int colunaUf, int colunaCidade, int colunaImovel,
                            int colunaPreco, int colunaDesconto, int colunaModalidade,
                            int colunaBairro, int colunaEndereco, int colunaAvaliacao, int colunaFinanciamento,
                            int colunaDescricao, int colunaLink,
                            int colunaLatitude, int colunaLongitude, int colunaGeoStatus,
                            int colunaRefLatitude, int colunaRefLongitude,
                            int colunaRefNivel, int colunaRefNome,
                            String dataPublicacao, String dataCaptura) {}
}
