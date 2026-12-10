package br.com.findup.findup.service;

import br.com.findup.findup.entity.ImovelEvento;
import br.com.findup.findup.repository.ImovelEventoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Grava as mudanças no histórico compartilhado (sem repetir a chave de deduplicação) e dispara as notificações. */
@Service
public class EventoImovelService {

    private static final Logger log = LoggerFactory.getLogger(EventoImovelService.class);

    private final ImovelEventoRepository repository;
    private final NotificacaoService notificacaoService;
    private final Clock relogio;

    public EventoImovelService(ImovelEventoRepository repository, NotificacaoService notificacaoService, Clock relogio) {
        this.repository = repository;
        this.notificacaoService = notificacaoService;
        this.relogio = relogio;
    }

    @Transactional
    public List<ImovelEvento> registrar(String numeroImovel, List<MudancaDetectada> mudancas) {
        List<ImovelEvento> novos = new ArrayList<>();
        for (MudancaDetectada m : mudancas) {
            if (repository.existsByChaveDeduplicacao(m.chaveDeduplicacao())) continue;
            ImovelEvento evento = repository.save(new ImovelEvento(numeroImovel, m.tipo(), m.campo(),
                    m.valorAnterior(), m.valorNovo(), m.origem(), OffsetDateTime.now(relogio), m.chaveDeduplicacao()));
            log.info("Alerta {} no imóvel {}: {} -> {}", m.tipo(), numeroImovel, m.valorAnterior(), m.valorNovo());
            notificacaoService.notificar(evento);
            novos.add(evento);
        }
        return novos;
    }

    public List<ImovelEvento> historico(String numeroImovel) {
        return repository.findByNumeroImovelOrderByDetectadoEmDescIdDesc(numeroImovel);
    }
}
