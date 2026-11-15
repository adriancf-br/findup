package br.com.findup.findup.controller;

import br.com.findup.findup.service.CaixaDownloadService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
public class CaixaDownloadController {

    private final CaixaDownloadService caixaDownloadService;

    public CaixaDownloadController(CaixaDownloadService caixaDownloadService) {
        this.caixaDownloadService = caixaDownloadService;
    }

    @GetMapping("/api/caixa/download")
    public ResponseEntity<byte[]> baixarCsv(
            @RequestParam String estado) throws IOException, InterruptedException {

        byte[] arquivo = caixaDownloadService.baixarArquivo(estado);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=Lista_imoveis_" + estado + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(arquivo);
    }
}