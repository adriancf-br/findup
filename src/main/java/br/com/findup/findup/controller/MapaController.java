package br.com.findup.findup.controller;

import br.com.findup.findup.service.BairroGeocodingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class MapaController {

    private final BairroGeocodingService geocodingService;

    public MapaController(BairroGeocodingService geocodingService) {
        this.geocodingService = geocodingService;
    }

    @GetMapping("/api/mapa/bairro")
    public ResponseEntity<?> localizarBairro(
            @RequestParam String bairro,
            @RequestParam String cidade,
            @RequestParam String estado) {
        if (bairro.isBlank() || cidade.isBlank() || estado.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("erro", "Bairro, cidade e estado são obrigatórios."));
        }
        BairroGeocodingService.Coordenada coordenada =
                geocodingService.localizar(bairro, cidade, estado);
        if (coordenada == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(coordenada);
    }
}
