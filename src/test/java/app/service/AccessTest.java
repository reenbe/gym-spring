package app.service;

import app.TestUser;
import app.domain.MemberType;
import app.domain.NotFoundException;
import app.repository.InMemoryMemberRepository;
import app.repository.InMemorySessionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AccessTest {
    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final InMemorySessionRepository sessions = new InMemorySessionRepository();
    private final GymService admin = new GymService(members, sessions, TestUser.ADMIN);
    private final GymService alice = new GymService(members, sessions, new TestUser("alice", false));
    private final GymService bob = new GymService(members, sessions, new TestUser("bob", false));

    @Test
    void otherUserCannotChangeCardOrBooking() {
        var card = alice.addMember(MemberType.SILVER, "Alice", 25);
        int id = card.getId();
        int from = admin.addSession("Yoga", 2).getId();
        int to = admin.addSession("Pilates", 3).getId();
        alice.book(from, id);

        assertThrows(NotFoundException.class, () -> bob.updateMember(id, null, "Bob", 32));
        assertThrows(NotFoundException.class, () -> bob.deleteMember(id));
        assertThrows(NotFoundException.class, () -> bob.book(to, id));
        assertThrows(NotFoundException.class, () -> bob.cancel(from, id));
        assertThrows(NotFoundException.class, () -> bob.transfer(id, from, to));
        assertThrows(NotFoundException.class, () -> bob.sessionsOf(id));
        assertTrue(bob.listMembers(null, null, null).isEmpty());
        assertTrue(bob.membersOf(from).isEmpty());
        assertEquals(List.of(card), alice.membersOf(from));
        assertTrue(admin.membersOf(to).isEmpty());
        assertEquals(1, card.getVisits());
        assertEquals("Alice", card.getName());
    }

    @Test
    void onlyAdminCanChangeSchedule() {
        int id = admin.addSession("Yoga", 2).getId();
        assertThrows(AccessDeniedException.class, () -> alice.addSession("Spin", 5));
        assertThrows(AccessDeniedException.class, () -> alice.updateSession(id, "Spin", 1));
        assertThrows(AccessDeniedException.class, () -> alice.deleteSession(id));
        assertEquals(1, alice.listSessions(null, null).size());
        assertEquals("Yoga", alice.getSession(id).getName());
    }
}
