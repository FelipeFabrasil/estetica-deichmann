package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.Procedure;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcedureRepository extends JpaRepository<Procedure, UUID> {
    List<Procedure> findAllByOrderByNameAsc();
    List<Procedure> findByActiveTrueOrderByNameAsc();
}
