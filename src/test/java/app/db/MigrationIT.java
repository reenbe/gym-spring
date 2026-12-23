package app.db;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationIT extends AbstractDbIT {

    private static final String SCHEMA = "upgrade_check";

    @Value("${spring.datasource.url}")
    private String url;

    @Value("${spring.datasource.username}")
    private String user;

    @Value("${spring.datasource.password}")
    private String password;

    @AfterEach
    void dropSchema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test
    void applicationDatabaseHasAllMigrationsApplied() {
        List<String> versions = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank",
                String.class);
        assertTrue(versions.size() >= 3, "версии миграций: " + versions);
        assertEquals("1", versions.get(0));
        assertEquals("2", versions.get(1));
        assertEquals("3", versions.get(2));
    }

    @Test
    void upgradeFromVersionOneKeepsExistingData() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");

        Flyway.configure()
                .dataSource(url, user, password)
                .schemas(SCHEMA)
                .target("1")
                .load()
                .migrate();

        JdbcTemplate old = new JdbcTemplate(new DriverManagerDataSource(url, user, password));
        old.update("INSERT INTO " + SCHEMA + ".members (type, name, age) VALUES ('GOLD', 'Old member', 33)");
        old.update("INSERT INTO " + SCHEMA + ".sessions (name, capacity) VALUES ('Old session', 7)");
        old.update("INSERT INTO " + SCHEMA + ".bookings (session_id, member_id) VALUES (1, 1)");

        Flyway.configure()
                .dataSource(url, user, password)
                .schemas(SCHEMA)
                .load()
                .migrate();

        assertEquals("admin", old.queryForObject("SELECT owner_login FROM " + SCHEMA + ".members WHERE id = 1", String.class));
        assertEquals("Old member", old.queryForObject("SELECT name FROM " + SCHEMA + ".members WHERE id = 1", String.class));
        assertEquals(7, old.queryForObject("SELECT capacity FROM " + SCHEMA + ".sessions WHERE id = 1", Integer.class));
        assertEquals(1, old.queryForObject("SELECT count(*) FROM " + SCHEMA + ".bookings", Integer.class));
        assertEquals("Основной зал", old.queryForObject("SELECT room FROM " + SCHEMA + ".sessions WHERE id = 1", String.class));
    }
}
