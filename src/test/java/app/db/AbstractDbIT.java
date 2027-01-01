package app.db;

import app.TestUser;
import app.security.CurrentUser;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;

@Import(AbstractDbIT.TestAccess.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.jpa.properties.hibernate.generate_statistics=true")
abstract class AbstractDbIT extends PostgresIT {

    @TestConfiguration
    static class TestAccess {
        @Bean
        @Primary
        CurrentUser testUser() {
            return TestUser.ADMIN;
        }
    }

    protected int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }
}
