package br.com.findup.findup.controller;

import br.com.findup.findup.dto.IndicadoresCaixa;
import br.com.findup.findup.dto.ImovelCaixaDTO;
import br.com.findup.findup.dto.ResumoDashboard;
import br.com.findup.findup.service.CaixaCsvService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
public class CaixaCidadeController {

    private final CaixaCsvService csvService;

    public CaixaCidadeController(CaixaCsvService csvService) {
        this.csvService = csvService;
    }

    @GetMapping("/api/caixa/estados")
    public List<String> listarEstados() throws IOException {
        return csvService.extrairEstados();
    }

    @GetMapping("/api/caixa/cidades")
    public List<String> listarCidades(@RequestParam String estado) throws IOException {
        return csvService.extrairCidades(estado);
    }

    @GetMapping("/api/caixa/indicadores")
    public IndicadoresCaixa obterIndicadores() throws IOException {
        return csvService.obterIndicadores();
    }

    @GetMapping("/api/caixa/dashboard")
    public ResumoDashboard obterResumoDashboard() throws IOException {
        return csvService.obterResumoDashboard();
    }

    @GetMapping("/api/caixa/imoveis")
    public List<ImovelCaixaDTO> listarImoveis(
            @RequestParam String estado,
            @RequestParam String cidade) throws IOException {
        return csvService.listarImoveis(estado, cidade);
    }
}
