package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.ClientPackage;
import br.com.esteticadeichmann.domain.ClientPackageStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientPackageRepository extends JpaRepository<ClientPackage, UUID> {

    boolean existsByClientIdAndNotes(UUID clientId, String notes);

    @Query(
            """
            select cp from ClientPackage cp
            join fetch cp.client
            join fetch cp.packageTemplate t
            left join fetch t.procedure
            where cp.client.id = :clientId
            order by cp.startedAt desc
            """)
    List<ClientPackage> findByClientIdOrderByStartedAtDesc(@Param("clientId") UUID clientId);

    @Query(
            """
            select cp from ClientPackage cp
            join fetch cp.client
            join fetch cp.packageTemplate t
            left join fetch t.procedure
            where cp.client.id = :clientId and cp.status = :status
            order by cp.startedAt desc
            """)
    List<ClientPackage> findByClientIdAndStatusOrderByStartedAtDesc(
            @Param("clientId") UUID clientId, @Param("status") ClientPackageStatus status);

    @Query(
            """
            select cp from ClientPackage cp
            join fetch cp.client c
            join fetch cp.packageTemplate t
            left join fetch t.procedure
            where cp.status = :status
              and c.active = true
            order by cp.startedAt desc
            """)
    List<ClientPackage> findByStatusOrderByStartedAtDesc(@Param("status") ClientPackageStatus status);

    @Query(
            """
            select cp from ClientPackage cp
            join fetch cp.client c
            join fetch cp.packageTemplate t
            left join fetch t.procedure
            where c.active = true
            order by cp.startedAt desc
            """)
    List<ClientPackage> findAllFetchedOrderByStartedAtDesc();

    @Query(
            """
            select cp from ClientPackage cp
            join fetch cp.client c
            join fetch cp.packageTemplate t
            left join fetch t.procedure
            where cp.status = :status
              and c.active = true
              and cp.pausedAt is not null
              and cp.pausedAt <= :pausedBefore
            order by cp.pausedAt asc
            """)
    List<ClientPackage> findPausedFollowUp(
            @Param("status") ClientPackageStatus status, @Param("pausedBefore") LocalDateTime pausedBefore);

    @Query(
            """
            select count(cp) from ClientPackage cp
            where cp.status = :status
              and cp.client.active = true
              and cp.pausedAt is not null
              and cp.pausedAt <= :pausedBefore
            """)
    long countByStatusAndPausedAtLessThanEqual(
            @Param("status") ClientPackageStatus status, @Param("pausedBefore") LocalDateTime pausedBefore);
}
