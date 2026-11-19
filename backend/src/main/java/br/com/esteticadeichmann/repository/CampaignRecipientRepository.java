package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.CampaignRecipient;
import br.com.esteticadeichmann.domain.ReminderStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CampaignRecipientRepository extends JpaRepository<CampaignRecipient, UUID> {

    @Query("""
            SELECT r FROM CampaignRecipient r
            JOIN FETCH r.client
            WHERE r.campaign.id = :campaignId
              AND r.status = :status
            """)
    List<CampaignRecipient> findByCampaignAndStatus(
            @Param("campaignId") UUID campaignId, @Param("status") ReminderStatus status);
}
