package app.db;

import app.domain.Member;
import app.domain.MemberType;
import app.domain.RuleViolationException;
import app.domain.Session;
import app.service.GymService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransactionIT extends AbstractDbIT {

    @Autowired
    private GymService service;

    @Test
    void transferChangesBothSessionsAtOnce() {
        Member member = service.addMember(MemberType.SILVER, "Ivan", 30);
        Session from = service.addSession("From", 5);
        Session to = service.addSession("To", 5);
        service.book(from.getId(), member.getId());

        service.transfer(member.getId(), from.getId(), to.getId());

        assertEquals(0, count("SELECT count(*) FROM bookings WHERE session_id = ?", from.getId()));
        assertEquals(1, count("SELECT count(*) FROM bookings WHERE session_id = ? AND member_id = ?",
                to.getId(), member.getId()));
        assertEquals(1, count("SELECT visits FROM members WHERE id = ?", member.getId()));
    }

    @Test
    void failedTransferLeavesNoPartialChanges() {
        Member member = service.addMember(MemberType.SILVER, "Ivan", 30);
        Member other = service.addMember(MemberType.REGULAR, "Anna", 30);
        Session from = service.addSession("From", 5);
        Session full = service.addSession("Full", 1);
        service.book(from.getId(), member.getId());
        service.book(full.getId(), other.getId());

        assertThrows(RuleViolationException.class,
                () -> service.transfer(member.getId(), from.getId(), full.getId()));

        assertEquals(1, count("SELECT count(*) FROM bookings WHERE session_id = ? AND member_id = ?",
                from.getId(), member.getId()));
        assertEquals(1, count("SELECT count(*) FROM bookings WHERE session_id = ?", full.getId()));
        assertEquals(1, count("SELECT visits FROM members WHERE id = ?", member.getId()));
        assertEquals(List.of(member.getId()), service.getSession(from.getId()).getMemberIds());
    }

    @Test
    void failedBookingLeavesNoPartialChanges() {
        Member member = service.addMember(MemberType.SILVER, "Ivan", 30);
        Member other = service.addMember(MemberType.REGULAR, "Anna", 30);
        Session full = service.addSession("Full", 1);
        service.book(full.getId(), other.getId());

        assertThrows(RuleViolationException.class, () -> service.book(full.getId(), member.getId()));

        assertEquals(0, count("SELECT visits FROM members WHERE id = ?", member.getId()));
        assertEquals(1, count("SELECT count(*) FROM bookings"));
    }

    @Test
    void concurrentBookingsNeverExceedCapacity() throws Exception {
        int clients = 8;
        Session session = service.addSession("Yoga", 1);
        List<Integer> memberIds = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            memberIds.add(service.addMember(MemberType.REGULAR, "M" + i, 30).getId());
        }

        ExecutorService pool = Executors.newFixedThreadPool(clients);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int memberId : memberIds) {
            Callable<Boolean> task = () -> {
                start.await();
                try {
                    service.book(session.getId(), memberId);
                    return true;
                } catch (RuleViolationException e) {
                    return false;
                }
            };
            results.add(pool.submit(task));
        }
        start.countDown();
        int successes = 0;
        for (Future<Boolean> result : results) {
            try {
                if (result.get()) {
                    successes++;
                }
            } catch (ExecutionException e) {
                throw new AssertionError(e.getCause());
            }
        }
        pool.shutdown();

        assertEquals(1, successes);
        assertEquals(1, count("SELECT count(*) FROM bookings WHERE session_id = ?", session.getId()));
    }
}
