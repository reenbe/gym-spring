package app.db;

import app.domain.MemberType;
import app.service.GymService;
import app.service.SessionDetails;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueryCountIT extends AbstractDbIT {

    @Autowired
    private GymService service;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private void fill(int sessionCount) {
        List<Integer> members = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            members.add(service.addMember(MemberType.VIP, "Member " + i, 30).getId());
        }
        for (int i = 0; i < sessionCount; i++) {
            int sessionId = service.addSession("Session " + i, 20).getId();
            for (int j = 0; j < 3; j++) {
                service.book(sessionId, members.get((i + j) % members.size()));
            }
        }
    }

    private long statementsForList() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        List<SessionDetails> details = service.listSessionDetails(null, null);
        for (SessionDetails d : details) {
            assertEquals(3, d.members().size());
        }
        return statistics.getPrepareStatementCount();
    }

    @Test
    void listQueryCountDoesNotGrowWithListSize() {
        fill(10);
        long small = statementsForList();

        fill(50);
        long large = statementsForList();

        assertTrue(small <= 3, "запросов для 10 занятий: " + small);
        assertEquals(small, large, "число запросов не должно зависеть от размера списка");
    }

    @Test
    void membersOfSessionUsesOneQueryForAllMembers() {
        fill(1);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        service.membersOf(1);
        assertTrue(statistics.getPrepareStatementCount() <= 3,
                "запросов: " + statistics.getPrepareStatementCount());
    }
}
