package br.com.findup.findup.repository;

import br.com.findup.findup.entity.Favorito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface FavoritoRepository extends JpaRepository<Favorito, Long> {

    List<Favorito> findByEmailUsuarioOrderByCriadoEmDesc(String emailUsuario);

    Optional<Favorito> findByEmailUsuarioAndNumeroImovel(String emailUsuario, String numeroImovel);

    long countByEmailUsuario(String emailUsuario);

    @Transactional
    long deleteByEmailUsuarioAndNumeroImovel(String emailUsuario, String numeroImovel);
}
