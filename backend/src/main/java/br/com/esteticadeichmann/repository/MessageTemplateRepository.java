package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.MessageTemplate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageTemplateRepository extends JpaRepository<MessageTemplate, UUID> {
    Optional<MessageTemplate> findByCodeIgnoreCase(String code);
}
