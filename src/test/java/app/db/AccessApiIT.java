package app.db;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${GYM_TEST_DB_URL:jdbc:postgresql://localhost:5432/gym_test}",
        "spring.datasource.username=${GYM_TEST_DB_USER:gym}",
        "spring.datasource.password=${GYM_TEST_DB_PASSWORD:gym}",
        "GYM_ADMIN_PASSWORD=test-admin-4",
        "server.address=127.0.0.1"
})
class AccessApiIT {
    private static final String ADMIN = "admin:test-admin-4";
    private static final String ALICE = "alice:password1";
    private static final String BOB = "bob:password2";
    private static final String SESSION = "{\"name\":\"Yoga\",\"capacity\":2}";
    private static final String CARD = "{\"type\":\"SILVER\",\"name\":\"Private\",\"age\":28}";
    private static final String BOOK = "{\"memberId\":1}";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE bookings, sessions, members RESTART IDENTITY");
        jdbc.update("DELETE FROM accounts WHERE role = 'USER'");
    }

    private CompletableFuture<HttpResponse<String>> send(String auth, String method, String path, String json) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json));
        if (auth != null) {
            String basic = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + basic);
        }
        return client.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String check(int expected, String auth, String method, String path, String json) {
        var response = send(auth, method, path, json).join();
        assertEquals(expected, response.statusCode(), method + " " + path + " " + response.body());
        return response.body();
    }

    private void registerUsers() {
        check(201, null, "POST", "/auth/register", "{\"login\":\"Alice\",\"password\":\"password1\"}");
        check(201, null, "POST", "/auth/register", "{\"login\":\"bob\",\"password\":\"password2\"}");
    }

    @Test
    void fractionalAgeDoesNotCreateOrUpdateMember() {
        String invalid = "{\"type\":\"SILVER\",\"name\":\"Alice\",\"age\":120.9}";
        check(400, ADMIN, "POST", "/members", invalid);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM members", Integer.class));

        check(201, ADMIN, "POST", "/members", CARD);
        check(400, ADMIN, "PUT", "/members/1", invalid);
        assertEquals(28, jdbc.queryForObject("SELECT age FROM members WHERE id = 1", Integer.class));
    }

    @Test
    void fractionalIdsCannotChangeBookings() {
        registerUsers();
        check(201, ADMIN, "POST", "/sessions", SESSION);
        check(201, ADMIN, "POST", "/sessions", SESSION);
        for (int i = 0; i < 4; i++) {
            check(201, ALICE, "POST", "/members", CARD);
        }

        String invalid = "{\"memberId\":4.9}";
        check(400, ALICE, "POST", "/sessions/1/book", invalid);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM bookings", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT visits FROM members WHERE id = 4", Integer.class));

        check(200, ALICE, "POST", "/sessions/1/book", "{\"memberId\":4}");
        check(400, ALICE, "POST", "/sessions/1/cancel", invalid);
        check(400, ALICE, "POST", "/members/4/transfer", "{\"fromSessionId\":1.9,\"toSessionId\":2}");
        check(400, ALICE, "POST", "/members/4/transfer", "{\"fromSessionId\":1,\"toSessionId\":2.9}");
        assertEquals(1, jdbc.queryForObject("SELECT session_id FROM bookings WHERE member_id = 4", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT visits FROM members WHERE id = 4", Integer.class));
    }

    @Test
    void fractionalCapacityDoesNotCreateOrUpdateSession() {
        String invalid = "{\"name\":\"Yoga\",\"capacity\":3.5}";
        check(400, ADMIN, "POST", "/sessions", invalid);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM sessions", Integer.class));

        check(201, ADMIN, "POST", "/sessions", SESSION);
        check(400, ADMIN, "PUT", "/sessions/1", invalid);
        assertEquals(2, jdbc.queryForObject("SELECT capacity FROM sessions WHERE id = 1", Integer.class));
    }

    @Test
    void registrationCannotGrantPrivilegesOrOverwriteAccounts() {
        check(401, null, "GET", "/members", "");
        check(400, null, "POST", "/auth/register", "{\"login\":\"abc\",\"password\":\"short\"}");
        String body = "{\"login\":\"alice\",\"password\":\"password1\",\"role\":\"ADMIN\"}";
        var first = send(null, "POST", "/auth/register", body);
        var second = send(null, "POST", "/auth/register", body);
        assertEquals(List.of(201, 409), List.of(first.join().statusCode(), second.join().statusCode())
                .stream().sorted().toList());
        check(409, null, "POST", "/auth/register", "{\"login\":\"ALICE\",\"password\":\"password2\"}");
        check(401, "alice:password2", "GET", "/auth/me", "");
        assertTrue(check(200, ALICE, "GET", "/auth/me", "").contains("USER"));
        check(403, ALICE, "POST", "/sessions", SESSION);
        assertEquals("[]", check(200, ADMIN, "GET", "/sessions", ""));
    }

    @Test
    void privateCardsStayHiddenAcrossEndpointsAndFailedRequests() {
        registerUsers();
        check(201, ADMIN, "POST", "/sessions", SESSION);
        check(201, ADMIN, "POST", "/sessions", SESSION);
        check(201, ALICE, "POST", "/members", CARD);
        check(200, ALICE, "POST", "/sessions/1/book", BOOK);
        check(403, BOB, "PUT", "/sessions/1", SESSION);
        check(403, BOB, "DELETE", "/sessions/2", "");
        check(404, BOB, "GET", "/members/1", "");
        check(404, BOB, "GET", "/members/1/sessions", "");
        check(404, BOB, "PUT", "/members/1", CARD);
        check(404, BOB, "DELETE", "/members/1", "");
        check(404, BOB, "POST", "/sessions/2/book", BOOK);
        check(404, BOB, "POST", "/sessions/1/cancel", BOOK);
        String transfer = "{\"fromSessionId\":1,\"toSessionId\":2}";
        check(404, BOB, "POST", "/members/1/transfer", transfer);
        assertEquals("[]", check(200, BOB, "GET", "/members", ""));
        assertEquals("[]", check(200, BOB, "GET", "/sessions/1/members", ""));
        assertFalse(check(200, BOB, "GET", "/sessions", "").contains("Private"));
        assertTrue(check(200, BOB, "GET", "/sessions/1", "").contains("\"memberIds\":[]"));
        assertTrue(check(200, ADMIN, "GET", "/sessions/1/members", "").contains("Private"));
        assertTrue(check(200, ALICE, "GET", "/members/1", "").contains("\"visits\":1"));
        check(200, ALICE, "POST", "/members/1/transfer", transfer);
        check(200, ALICE, "POST", "/sessions/2/cancel", BOOK);
        check(204, ADMIN, "DELETE", "/sessions/2", "");
    }

    @Test
    void twoUsersCompeteForOnePlace() {
        registerUsers();
        check(201, ADMIN, "POST", "/sessions", "{\"name\":\"Yoga\",\"capacity\":1}");
        check(201, ALICE, "POST", "/members", CARD);
        check(201, BOB, "POST", "/members", CARD);
        var a = send(ALICE, "POST", "/sessions/1/book", BOOK);
        var b = send(BOB, "POST", "/sessions/1/book", "{\"memberId\":2}");
        assertEquals(List.of(200, 409), List.of(a.join().statusCode(), b.join().statusCode())
                .stream().sorted().toList());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM bookings", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT sum(visits) FROM members", Integer.class));
    }
}
