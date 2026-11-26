package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.ReminderSettings;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReminderSettingsRepository extends JpaRepository<ReminderSettings, UUID> {

    @Query("SELECT s FROM ReminderSettings s ORDER BY s.updatedAt DESC")
    java.util.List<ReminderSettings> findAllOrdered();

    default Optional<ReminderSettings> findSingleton() {
        return findAllOrdered().stream().findFirst();
    }
}
