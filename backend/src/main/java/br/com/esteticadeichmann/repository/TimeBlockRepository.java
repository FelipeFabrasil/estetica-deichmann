package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.TimeBlock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimeBlockRepository extends JpaRepository<TimeBlock, UUID> {

    @Query("""
            SELECT b FROM TimeBlock b
            WHERE b.professional.id = :professionalId
              AND b.startAt < :rangeEnd
              AND b.endAt > :rangeStart
            ORDER BY b.startAt ASC
            """)
    List<TimeBlock> findInRange(
            @Param("professionalId") UUID professionalId,
            @Param("rangeStart") LocalDateTime rangeStart,
            @Param("rangeEnd") LocalDateTime rangeEnd);

    @Query("""
            SELECT COUNT(b) > 0 FROM TimeBlock b
            WHERE b.professional.id = :professionalId
              AND b.startAt < :endAt
              AND b.endAt > :startAt
            """)
    boolean hasOverlap(
            @Param("professionalId") UUID professionalId,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt);
}
