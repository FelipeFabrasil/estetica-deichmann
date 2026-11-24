package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.Professional;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProfessionalRepository extends JpaRepository<Professional, UUID> {

    List<Professional> findAllByOrderByNameAsc();

    List<Professional> findByActiveTrueOrderByNameAsc();

    @Query("SELECT p FROM Professional p ORDER BY p.createdAt ASC LIMIT 1")
    Optional<Professional> findFirstByOrderByCreatedAtAsc();
}
