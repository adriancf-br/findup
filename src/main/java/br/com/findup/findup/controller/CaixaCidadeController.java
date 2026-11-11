package br.com.findup.findup.controller;

import br.com.findup.findup.service.CaixaCsvService;
import br.com.findup.findup.service.CaixaDownloadService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CaixaCidadeController {

    private final CaixaDownloadService downloadService;
    private final CaixaCsvService csvService;

    public CaixaCidadeController(
            CaixaDownloadService downloadService,
            CaixaCsvService csvService) {
        this.downloadService = downloadService;
        this.csvService = csvService;
    }

    @GetMapping("/api/caixa/cidades")
    public List<String> listarCidades(@RequestParam String estado)
            throws Exception {

        byte[] arquivo = downloadService.baixarArquivo(estado);

        return csvService.extrairCidades(arquivo);
    }
}