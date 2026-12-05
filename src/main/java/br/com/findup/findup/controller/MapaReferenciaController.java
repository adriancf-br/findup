package br.com.findup.findup.controller;

import br.com.findup.findup.service.MapaReferenciaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MapaReferenciaController {

    private final MapaReferenciaService mapaReferenciaService;

    public MapaReferenciaController(MapaReferenciaService mapaReferenciaService) {
        this.mapaReferenciaService = mapaReferenciaService;
    }

    @GetMapping("/api/mapa/referencia")
    public ResponseEntity<?> localizarReferencia(
            @RequestParam(defaultValue = "") String bairro,
            @RequestParam String cidade,
            @RequestParam String estado) {
        if (cidade.isBlank() || estado.isBlank()) {
            return ResponseEntity.badRequest().body("Cidade e estado são obrigatórios.");
        }

        MapaReferenciaService.Referencia referencia =
                mapaReferenciaService.localizar(bairro, cidade, estado);
        if (referencia == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(referencia);
    }
}
