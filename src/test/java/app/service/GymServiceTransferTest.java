package app.service;

import app.domain.InvalidDataException;
import app.domain.Member;
import app.domain.MemberType;
import app.domain.NotFoundException;
import app.domain.RuleViolationException;
import app.domain.Session;
import app.repository.InMemoryMemberRepository;
import app.repository.InMemorySessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GymServiceTransferTest {

    private GymService service;

    @BeforeEach
    void setUp() {
        service = new GymService(new InMemoryMemberRepository(), new InMemorySessionRepository(), app.TestUser.ADMIN);
    }

    @Test
    @DisplayName("Перевод снимает клиента с первого занятия и записывает на второе")
    void transferMovesMember() {
        Member member = service.addMember(MemberType.VIP, "Anna", 30);
        Session from = service.addSession("From", 5);
        Session to = service.addSession("To", 5);
        service.book(from.getId(), member.getId());

        TransferResult result = service.transfer(member.getId(), from.getId(), to.getId());

        assertTrue(result.from().isEmpty());
        assertEquals(List.of(member.getId()), result.to().getMemberIds());
        assertEquals(1, service.getMember(member.getId()).getVisits());
    }

    @Test
    @DisplayName("Перевод не меняет счётчик посещений клиента с лимитом")
    void transferKeepsLimitedVisits() {
        Member member = service.addMember(MemberType.SILVER, "Limit", 40);
        Session from = service.addSession("From", 5);
        Session to = service.addSession("To", 5);
        service.book(from.getId(), member.getId());

        service.transfer(member.getId(), from.getId(), to.getId());

        assertEquals(1, service.getMember(member.getId()).getVisits());
    }

    @Test
    @DisplayName("Перевод проверяет входные данные и существование ресурсов")
    void transferValidation() {
        Member member = service.addMember(MemberType.REGULAR, "Ivan", 25);
        Session s1 = service.addSession("S1", 5);
        Session s2 = service.addSession("S2", 5);
        service.book(s1.getId(), member.getId());

        assertThrows(InvalidDataException.class, () -> service.transfer(member.getId(), null, s2.getId()));
        assertThrows(InvalidDataException.class, () -> service.transfer(member.getId(), s1.getId(), null));
        assertThrows(InvalidDataException.class, () -> service.transfer(member.getId(), s1.getId(), s1.getId()));
        assertThrows(NotFoundException.class, () -> service.transfer(999, s1.getId(), s2.getId()));
        assertThrows(NotFoundException.class, () -> service.transfer(member.getId(), 999, s2.getId()));
        assertThrows(NotFoundException.class, () -> service.transfer(member.getId(), s1.getId(), 999));
    }

    @Test
    @DisplayName("Нельзя перевести клиента, не записанного на исходное занятие, или на заполненное занятие")
    void transferRules() {
        Member a = service.addMember(MemberType.REGULAR, "A", 25);
        Member b = service.addMember(MemberType.REGULAR, "B", 25);
        Session s1 = service.addSession("S1", 5);
        Session s2 = service.addSession("S2", 1);
        service.book(s1.getId(), a.getId());
        service.book(s2.getId(), b.getId());

        assertThrows(RuleViolationException.class, () -> service.transfer(b.getId(), s1.getId(), s2.getId()));
        assertThrows(RuleViolationException.class, () -> service.transfer(a.getId(), s1.getId(), s2.getId()));
    }

    @Test
    @DisplayName("Список занятий с подробностями содержит записанных клиентов и зал")
    void detailsListContainsMembersAndRoom() {
        Member ivan = service.addMember(MemberType.REGULAR, "Ivan", 25);
        Member anna = service.addMember(MemberType.GOLD, "Anna", 30);
        Session yoga = service.addSession("Yoga", 5, "Зал 2");
        service.addSession("Empty", 5);
        service.book(yoga.getId(), anna.getId());
        service.book(yoga.getId(), ivan.getId());

        List<SessionDetails> details = service.listSessionDetails(null, null);

        assertEquals(2, details.size());
        assertEquals("Зал 2", details.get(0).session().getRoom());
        assertEquals(List.of("Ivan", "Anna"), details.get(0).members().stream().map(Member::getName).toList());
        assertEquals(Session.DEFAULT_ROOM, details.get(1).session().getRoom());
        assertTrue(details.get(1).members().isEmpty());
    }

    @Test
    @DisplayName("Зал можно задать, изменить и оставить прежним; пустой зал запрещён")
    void roomRules() {
        Session session = service.addSession("Yoga", 5, " Зал 1 ");
        assertEquals("Зал 1", session.getRoom());
        assertEquals("Зал 1", service.updateSession(session.getId(), "Yoga", 5).getRoom());
        assertEquals("Зал 3", service.updateSession(session.getId(), "Yoga", 5, "Зал 3").getRoom());
        assertThrows(InvalidDataException.class, () -> service.addSession("Box", 5, "  "));
        assertThrows(InvalidDataException.class, () -> service.updateSession(session.getId(), "Yoga", 5, " "));
        assertEquals("Зал 3", service.getSession(session.getId()).getRoom());
    }
}
