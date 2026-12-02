package br.com.esteticadeichmann.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Idempotent DDL patches for columns Hibernate {@code ddl-auto: update} may fail to add on
 * populated Postgres (NOT NULL without DEFAULT). Runs before {@link DataSeeder}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaRepair implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaRepair.class);

    private final JdbcTemplate jdbcTemplate;

    public SchemaRepair(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        // #40 added reminderManualSchedule as NOT NULL boolean without DEFAULT → SchemaUpdate
        // skipped the column on prod appointments; every appointment SELECT then 500'd.
        jdbcTemplate.execute(
                """
                ALTER TABLE appointments
                ADD COLUMN IF NOT EXISTS reminder_manual_schedule boolean NOT NULL DEFAULT false
                """);
        log.info("Schema repair ensured appointments.reminder_manual_schedule exists");

        // Soft-delete for clients — same NOT NULL + DEFAULT pattern as above.
        jdbcTemplate.execute(
                """
                ALTER TABLE clients
                ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true
                """);
        log.info("Schema repair ensured clients.active exists");
    }
}
