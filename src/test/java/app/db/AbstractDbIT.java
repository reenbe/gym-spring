package app.db;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${GYM_TEST_DB_URL:jdbc:postgresql://localhost:5432/gym_test}",
        "spring.datasource.username=${GYM_TEST_DB_USER:gym}",
        "spring.datasource.password=${GYM_TEST_DB_PASSWORD:gym}",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
abstract class AbstractDbIT {

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE TABLE bookings, sessions, members RESTART IDENTITY CASCADE");
    }

    protected int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }
}
