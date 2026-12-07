package br.com.findup.findup.controller;

import br.com.findup.findup.service.GarimpoService;
import br.com.findup.findup.service.GarimpoService.ResultadoGarimpo;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/garimpo")
public class GarimpoController {

    private final GarimpoService garimpoService;

    public GarimpoController(GarimpoService garimpoService) {
        this.garimpoService = garimpoService;
    }

    @PostMapping("/investigar")
    public List<ResultadoGarimpo> investigar(@RequestBody RequisicaoGarimpo requisicao) {
        try {
            return garimpoService.investigar(requisicao == null ? null : requisicao.numerosImoveis());
        } catch (IllegalArgumentException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, erro.getMessage());
        } catch (IllegalStateException erro) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, erro.getMessage());
        }
    }

    public record RequisicaoGarimpo(List<String> numerosImoveis) {}
}