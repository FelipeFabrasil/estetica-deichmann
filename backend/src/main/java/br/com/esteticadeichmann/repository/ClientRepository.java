package br.com.esteticadeichmann.repository;

import br.com.esteticadeichmann.domain.Client;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientRepository extends JpaRepository<Client, UUID> {

    Optional<Client> findByWhatsapp(String whatsapp);

    @Query("""
            SELECT c FROM Client c
            WHERE c.active = true
              AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%'))
               OR c.whatsapp LIKE CONCAT('%', :q, '%'))
            ORDER BY c.name ASC
            """)
    List<Client> search(@Param("q") String q);

    List<Client> findByActiveTrueOrderByNameAsc();

    @Query("""
            SELECT c FROM Client c
            WHERE c.active = true
              AND c.birthDate IS NOT NULL
              AND month(c.birthDate) = :month
              AND day(c.birthDate) = :day
            ORDER BY c.name ASC
            """)
    List<Client> findByBirthdayMonthAndDay(@Param("month") int month, @Param("day") int day);
}
