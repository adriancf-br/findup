package br.com.findup.findup.repository;

import br.com.findup.findup.entity.ImovelEvento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ImovelEventoRepository extends JpaRepository<ImovelEvento, Long> {

    boolean existsByChaveDeduplicacao(String chaveDeduplicacao);

    List<ImovelEvento> findByNumeroImovelOrderByDetectadoEmDescIdDesc(String numeroImovel);

    /** Eventos dos imóveis informados, do mais novo para o mais antigo (para "última novidade" e contagem). */
    @Query("select e from ImovelEvento e where e.numeroImovel in :numeros order by e.detectadoEm desc, e.id desc")
    List<ImovelEvento> listarDosImoveis(@Param("numeros") Collection<String> numeros);
}
