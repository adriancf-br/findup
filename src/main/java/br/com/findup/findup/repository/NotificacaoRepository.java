package br.com.findup.findup.repository;

import br.com.findup.findup.entity.Notificacao;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Long> {

    boolean existsByEmailUsuarioAndEventoId(String emailUsuario, Long eventoId);

    List<Notificacao> findByEmailUsuarioOrderByCriadaEmDescIdDesc(String emailUsuario, Pageable pagina);

    long countByEmailUsuarioAndLidaFalse(String emailUsuario);

    @Transactional
    @Modifying
    @Query("update Notificacao n set n.lida = true where n.emailUsuario = :email and n.lida = false")
    int marcarTodasLidas(@Param("email") String email);

    @Transactional
    @Modifying
    @Query("update Notificacao n set n.lida = true where n.emailUsuario = :email and n.id in :ids")
    int marcarLidas(@Param("email") String email, @Param("ids") Collection<Long> ids);
}
