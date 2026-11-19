package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.BirthdaySend;
import br.com.esteticadeichmann.domain.ReminderStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BirthdaySendRepository extends JpaRepository<BirthdaySend, UUID> {

    boolean existsByClientIdAndYear(UUID clientId, int year);

    Optional<BirthdaySend> findByClientIdAndYear(UUID clientId, int year);

    @Query("""
            SELECT b FROM BirthdaySend b
            JOIN FETCH b.client
            WHERE b.year = :year
              AND (:status IS NULL OR b.status = :status)
            ORDER BY b.createdAt DESC
            """)
    List<BirthdaySend> findByYearAndOptionalStatus(
            @Param("year") int year, @Param("status") ReminderStatus status);

    @Query("""
            SELECT b FROM BirthdaySend b
            JOIN FETCH b.client
            WHERE b.id = :id
            """)
    Optional<BirthdaySend> findDetailedById(@Param("id") UUID id);
}
