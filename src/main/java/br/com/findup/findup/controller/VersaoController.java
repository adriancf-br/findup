package br.com.findup.findup.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Disponibiliza os metadados da versão que está efetivamente em execução.
 */
@RestController
public class VersaoController {

    private final BuildProperties buildProperties;
    private final String commit;

    public VersaoController(
            BuildProperties buildProperties,
            @Value("${GIT_COMMIT:local}") String commit) {
        this.buildProperties = buildProperties;
        this.commit = commit;
    }

    @GetMapping("/api/versao")
    public Map<String, Object> obterVersao() {
        Instant buildTime = buildProperties.getTime();
        return Map.of(
                "versao", buildProperties.getVersion(),
                "build", buildProperties.getName(),
                "dataBuild", buildTime != null ? buildTime.toString() : "indisponível",
                "commit", commit
        );
    }
}
