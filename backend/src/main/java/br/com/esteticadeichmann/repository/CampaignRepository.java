package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.Campaign;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CampaignRepository extends JpaRepository<Campaign, UUID> {

    @Query("""
            SELECT DISTINCT c FROM Campaign c
            LEFT JOIN FETCH c.procedure
            LEFT JOIN FETCH c.recipients
            ORDER BY c.createdAt DESC
            """)
    List<Campaign> findAllDetailed();

    @Query("""
            SELECT c FROM Campaign c
            LEFT JOIN FETCH c.procedure
            LEFT JOIN FETCH c.recipients r
            LEFT JOIN FETCH r.client
            WHERE c.id = :id
            """)
    Optional<Campaign> findDetailedById(@Param("id") UUID id);
}
