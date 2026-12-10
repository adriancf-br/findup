package br.com.findup.findup.service;

import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.entity.ImovelEvento;
import br.com.findup.findup.entity.Notificacao;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.NotificacaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

/** Cria as notificações de cada evento conforme o nível do sino de cada usuário e entrega pelos canais. */
@Service
public class NotificacaoService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoService.class);

    private final NotificacaoRepository repository;
    private final FavoritoRepository favoritoRepository;
    private final ObjectProvider<CanalNotificacao> canais;
    private final Clock relogio;

    public NotificacaoService(NotificacaoRepository repository, FavoritoRepository favoritoRepository,
                              ObjectProvider<CanalNotificacao> canais, Clock relogio) {
        this.repository = repository;
        this.favoritoRepository = favoritoRepository;
        this.canais = canais;
        this.relogio = relogio;
    }

    /**
     * Uma notificação para cada usuário com estrela no imóvel cujo nível permite a prioridade do evento
     * (TODAS recebe tudo; URGENTES só URGENTE; NENHUM nada). Nunca duplica (usuário, evento).
     */
    @Transactional
    public List<Notificacao> notificar(ImovelEvento evento) {
        List<Notificacao> criadas = favoritoRepository.findByNumeroImovel(evento.getNumeroImovel()).stream()
                .filter(f -> f.getNivelAlerta().permite(evento.getPrioridade()))
                .map(Favorito::getEmailUsuario)
                .distinct()
                .filter(email -> !repository.existsByEmailUsuarioAndEventoId(email, evento.getId()))
                .map(email -> repository.save(new Notificacao(email, evento, OffsetDateTime.now(relogio))))
                .toList();
        for (Notificacao notificacao : criadas) {
            canais.orderedStream().forEach(canal -> {
                try {
                    canal.entregar(notificacao);
                } catch (RuntimeException erro) {
                    log.warn("Canal {} falhou ao entregar a notificação {}", canal.getClass().getSimpleName(),
                            notificacao.getId(), erro);
                }
            });
        }
        return criadas;
    }

    public List<Notificacao> listar(String email, int limite) {
        int tamanho = Math.clamp(limite, 1, 100);
        return repository.findByEmailUsuarioOrderByCriadaEmDescIdDesc(email, PageRequest.of(0, tamanho));
    }

    public long contarNaoLidas(String email) {
        return repository.countByEmailUsuarioAndLidaFalse(email);
    }

    public int marcarLidas(String email, Collection<Long> ids, boolean todas) {
        if (todas) return repository.marcarTodasLidas(email);
        if (ids == null || ids.isEmpty()) return 0;
        return repository.marcarLidas(email, ids);
    }
}
