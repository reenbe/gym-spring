package app.db;

import app.domain.GoldMember;
import app.domain.Member;
import app.domain.MemberType;
import app.domain.Session;
import app.service.GymService;
import app.service.SessionDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PersistenceIT extends AbstractDbIT {

    @Autowired
    private GymService service;

    @Test
    void relatedObjectsArePersistedAndReloaded() {
        Member member = service.addMember(MemberType.SILVER, "Ivan", 30);
        Session session = service.addSession("Yoga", 5, "Зал 2");
        service.book(session.getId(), member.getId());

        Session reloaded = service.getSession(session.getId());
        assertEquals("Зал 2", reloaded.getRoom());
        assertEquals(List.of(member.getId()), reloaded.getMemberIds());
        assertEquals(1, service.getMember(member.getId()).getVisits());
        assertEquals(1, count("SELECT count(*) FROM bookings WHERE session_id = ? AND member_id = ?",
                session.getId(), member.getId()));
        assertEquals("SILVER", jdbc.queryForObject("SELECT type FROM members WHERE id = ?", String.class, member.getId()));
    }

    @Test
    void memberSubtypeIsRestoredFromDatabase() {
        Member gold = service.addMember(MemberType.GOLD, "Gold", 40);
        Member loaded = service.getMember(gold.getId());
        assertEquals(MemberType.GOLD, loaded.type());
        assertInstanceOf(GoldMember.class, loaded);
    }

    @Test
    void defaultRoomIsStored() {
        Session session = service.addSession("Yoga", 5);
        assertEquals(Session.DEFAULT_ROOM, jdbc.queryForObject(
                "SELECT room FROM sessions WHERE id = ?", String.class, session.getId()));
    }

    @Test
    void detailsListContainsMemberNames() {
        Member member = service.addMember(MemberType.VIP, "Anna", 30);
        Session session = service.addSession("Yoga", 5);
        service.book(session.getId(), member.getId());

        List<SessionDetails> details = service.listSessionDetails(null, null);
        assertEquals(1, details.size());
        assertEquals("Anna", details.get(0).members().get(0).getName());
    }

    @Test
    void databaseRejectsBookingOfMissingMember() {
        Session session = service.addSession("Yoga", 5);
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO bookings (session_id, member_id) VALUES (?, ?)", session.getId(), 9999));
    }

    @Test
    void databaseRejectsBookingOfMissingSession() {
        Member member = service.addMember(MemberType.REGULAR, "Ivan", 30);
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO bookings (session_id, member_id) VALUES (?, ?)", 9999, member.getId()));
    }

    @Test
    void databaseRejectsDuplicateBooking() {
        Member member = service.addMember(MemberType.REGULAR, "Ivan", 30);
        Session session = service.addSession("Yoga", 5);
        service.book(session.getId(), member.getId());
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO bookings (session_id, member_id) VALUES (?, ?)",
                        session.getId(), member.getId()));
    }

    @Test
    void databaseRejectsDeletingReferencedRows() {
        Member member = service.addMember(MemberType.REGULAR, "Ivan", 30);
        Session session = service.addSession("Yoga", 5);
        service.book(session.getId(), member.getId());
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("DELETE FROM members WHERE id = ?", member.getId()));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("DELETE FROM sessions WHERE id = ?", session.getId()));
    }

    @Test
    void databaseChecksProtectDomainRules() {
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO members (owner_login, type, name, age) VALUES ('admin', 'VIP', 'A', 5)"));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO members (owner_login, type, name, age) VALUES ('admin', 'PLATINUM', 'A', 30)"));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO sessions (name, capacity) VALUES ('X', 0)"));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO sessions (name, capacity, room) VALUES ('X', 5, '  ')"));
    }
}
