package br.com.findup.findup.repository;

import br.com.findup.findup.entity.Favorito;
import br.com.findup.findup.entity.NivelAlerta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FavoritoRepository extends JpaRepository<Favorito, Long> {

    List<Favorito> findByEmailUsuarioOrderByCriadoEmDesc(String emailUsuario);

    Optional<Favorito> findByEmailUsuarioAndNumeroImovel(String emailUsuario, String numeroImovel);

    long countByEmailUsuario(String emailUsuario);

    long countByEmailUsuarioAndNivelAlerta(String emailUsuario, NivelAlerta nivelAlerta);

    /** Estrelas de todos os usuários nos imóveis informados (para decidir quem recebe cada notificação). */
    List<Favorito> findByNumeroImovelIn(Collection<String> numerosImoveis);

    List<Favorito> findByNumeroImovel(String numeroImovel);

    /** Imóveis com pelo menos uma estrela. */
    @Query("select distinct f.numeroImovel from Favorito f")
    List<String> listarNumerosComEstrela();

    /** Imóveis com pelo menos uma estrela cujo sino não está em NENHUM (os que valem a consulta da página). */
    @Query("select distinct f.numeroImovel from Favorito f where f.nivelAlerta <> br.com.findup.findup.entity.NivelAlerta.NENHUM")
    List<String> listarNumerosComAlerta();

    @Transactional
    long deleteByEmailUsuarioAndNumeroImovel(String emailUsuario, String numeroImovel);
}
