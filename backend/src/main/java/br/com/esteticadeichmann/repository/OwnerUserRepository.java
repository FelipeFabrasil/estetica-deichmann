package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.OwnerUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OwnerUserRepository extends JpaRepository<OwnerUser, UUID> {
    Optional<OwnerUser> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<OwnerUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
