package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.PackageTemplate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PackageTemplateRepository extends JpaRepository<PackageTemplate, UUID> {
    List<PackageTemplate> findAllByOrderByNameAsc();

    List<PackageTemplate> findByActiveTrueOrderByNameAsc();

    java.util.Optional<PackageTemplate> findByNameIgnoreCase(String name);
}
