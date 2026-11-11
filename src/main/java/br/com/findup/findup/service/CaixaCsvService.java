
package br.com.findup.findup.service;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.TreeSet;

@Service
public class CaixaCsvService {

    public List<String> extrairCidades(byte[] arquivo) {

        String conteudo = new String(
                arquivo,
                StandardCharsets.ISO_8859_1
        );

        String[] linhas = conteudo.split("\\r?\\n");

        int linhaCabecalho = -1;
        int colunaUf = -1;
        int colunaCidade = -1;

        for (int i = 0; i < linhas.length; i++) {

            String[] colunas = linhas[i].split(";", -1);

            for (int j = 0; j < colunas.length; j++) {

                String nome = colunas[j]
                        .replace("\"", "")
                        .trim();

                if (nome.equalsIgnoreCase("UF")) {
                    colunaUf = j;
                }

                if (nome.equalsIgnoreCase("Cidade")) {
                    colunaCidade = j;
                }
            }

            if (colunaUf >= 0 && colunaCidade >= 0) {
                linhaCabecalho = i;
                break;
            }

            colunaUf = -1;
            colunaCidade = -1;
        }

        if (linhaCabecalho < 0) {
            throw new IllegalArgumentException(
                    "Cabeçalho do CSV da Caixa não encontrado."
            );
        }

        TreeSet<String> cidades = new TreeSet<>(
                String.CASE_INSENSITIVE_ORDER
        );

        for (int i = linhaCabecalho + 1; i < linhas.length; i++) {

            String[] colunas = linhas[i].split(";", -1);

            if (colunas.length <= Math.max(colunaUf, colunaCidade)) {
                continue;
            }

            String uf = colunas[colunaUf]
                    .replace("\"", "")
                    .trim();

            String cidade = colunas[colunaCidade]
                    .replace("\"", "")
                    .trim();

            if (uf.matches("[A-Z]{2}") && !cidade.isBlank()) {
                cidades.add(cidade);
            }
        }

        if (cidades.isEmpty()) {
            throw new IllegalArgumentException(
                    "Nenhuma cidade encontrada no CSV da Caixa."
            );
        }

        return List.copyOf(cidades);
    }
}
