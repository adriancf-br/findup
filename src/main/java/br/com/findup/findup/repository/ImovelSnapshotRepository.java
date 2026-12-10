package br.com.findup.findup.repository;

import br.com.findup.findup.entity.ImovelSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImovelSnapshotRepository extends JpaRepository<ImovelSnapshot, String> {
}
