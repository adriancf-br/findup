package br.com.findup.findup.service;

import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.entity.ImovelEvento;
import br.com.findup.findup.entity.NivelAlerta;
import br.com.findup.findup.entity.Notificacao;
import br.com.findup.findup.entity.OrigemEvento;
import br.com.findup.findup.entity.TipoEvento;
import br.com.findup.findup.repository.FavoritoRepository;
import br.com.findup.findup.repository.NotificacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Quem recebe cada evento conforme o nível do sino. */
@ExtendWith(MockitoExtension.class)
class NotificacaoServiceTest {

    private static final String NUMERO = "8787710707197";

    @Mock private NotificacaoRepository repository;
    @Mock private FavoritoRepository favoritoRepository;
    @Mock private ObjectProvider<CanalNotificacao> canais;
    @Mock private CanalNotificacao canalEmail;

    private NotificacaoService servico;

    @BeforeEach
    void preparar() {
        Clock relogio = Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        servico = new NotificacaoService(repository, favoritoRepository, canais, relogio);
        lenient().when(canais.orderedStream()).thenAnswer(i -> Stream.of(canalEmail));
        lenient().when(repository.save(any(Notificacao.class))).thenAnswer(i -> i.getArgument(0));
        when(favoritoRepository.findByNumeroImovel(NUMERO)).thenReturn(List.of(
                estrela("todas@exemplo.com", NivelAlerta.TODAS),
                estrela("urgentes@exemplo.com", NivelAlerta.URGENTES),
                estrela("nenhum@exemplo.com", NivelAlerta.NENHUM)));
    }

    private static Favorito estrela(String email, NivelAlerta nivel) {
        Favorito f = new Favorito();
        f.setEmailUsuario(email);
        f.setNumeroImovel(NUMERO);
        f.setNivelAlerta(nivel);
        return f;
    }

    private static ImovelEvento evento(TipoEvento tipo) {
        ImovelEvento e = new ImovelEvento(NUMERO, tipo, "campo", "antes", "depois", OrigemEvento.PAGINA,
                OffsetDateTime.now(), NUMERO + "|" + tipo);
        ReflectionTestUtils.setField(e, "id", 7L);
        return e;
    }

    private static List<String> emails(List<Notificacao> notificacoes) {
        return notificacoes.stream().map(Notificacao::getEmailUsuario).toList();
    }

    @Test
    void urgenteVaiParaTodasEUrgentes() {
        List<Notificacao> criadas = servico.notificar(evento(TipoEvento.DISPUTA));

        assertThat(emails(criadas)).containsExactlyInAnyOrder("todas@exemplo.com", "urgentes@exemplo.com");
        verify(canalEmail, org.mockito.Mockito.times(2)).entregar(any());
    }

    @Test
    void importanteSoVaiParaTodas() {
        assertThat(emails(servico.notificar(evento(TipoEvento.PRECO)))).containsExactly("todas@exemplo.com");
    }

    @Test
    void informativoSoVaiParaTodas() {
        assertThat(emails(servico.notificar(evento(TipoEvento.OUTRO)))).containsExactly("todas@exemplo.com");
    }

    @Test
    void naoDuplicaUsuarioEEvento() {
        when(repository.existsByEmailUsuarioAndEventoId(anyString(), anyLong())).thenReturn(false);
        when(repository.existsByEmailUsuarioAndEventoId(eq("todas@exemplo.com"), eq(7L))).thenReturn(true);

        List<Notificacao> criadas = servico.notificar(evento(TipoEvento.ENCERRADA));

        assertThat(emails(criadas)).containsExactly("urgentes@exemplo.com");
        verify(repository, never()).save(org.mockito.ArgumentMatchers.argThat(
                (Notificacao n) -> n.getEmailUsuario().equals("todas@exemplo.com")));
    }
}
