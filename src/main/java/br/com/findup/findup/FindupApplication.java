package br.com.findup.findup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.time.ZoneId;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class FindupApplication {
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    /** Relógio da aplicação no fuso de Brasília; nos testes, um Clock fixo controla "agora". */
    @Bean
    public Clock relogio() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }

    public static void main(String[] args) {
        SpringApplication.run(FindupApplication.class, args);
    }
}
