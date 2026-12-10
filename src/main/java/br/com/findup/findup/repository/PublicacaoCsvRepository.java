package br.com.findup.findup.repository;

import br.com.findup.findup.entity.PublicacaoCsv;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface PublicacaoCsvRepository extends JpaRepository<PublicacaoCsv, LocalDate> {

    Optional<PublicacaoCsv> findFirstByValidaTrueOrderByDataGeracaoDesc();
}
