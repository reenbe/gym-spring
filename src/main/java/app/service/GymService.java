package app.service;

import app.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import app.domain.GoldMember;
import app.domain.InvalidDataException;
import app.domain.Member;
import app.domain.MemberType;
import app.domain.NotFoundException;
import app.domain.RegularMember;
import app.domain.RuleViolationException;
import app.domain.Session;
import app.domain.SilverMember;
import app.domain.VipMember;
import app.repository.MemberRepository;
import app.repository.SessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class GymService {

    private final MemberRepository members;
    private final SessionRepository sessions;

    private final CurrentUser user;

    public GymService(MemberRepository members, SessionRepository sessions, CurrentUser user) {
        this.user = user;
        this.members = members;
        this.sessions = sessions;
    }

    @Transactional
    public Member addMember(MemberType type, String name, Integer age) {
        if (type == null) {
            throw new InvalidDataException("поле type обязательно: REGULAR, VIP, SILVER или GOLD");
        }
        if (age == null) {
            throw new InvalidDataException("поле age обязательно");
        }
        Member member = switch (type) {
            case REGULAR -> new RegularMember(name, age);
            case VIP -> new VipMember(name, age);
            case SILVER -> new SilverMember(name, age);
            case GOLD -> new GoldMember(name, age);
        };
        member.assignOwner(user.login());
        return members.save(member);
    }

    @Transactional(readOnly = true)
    public Member getMember(int id) {
        return members.findById(id)
                .filter(this::canAccess)
                .orElseThrow(() -> new NotFoundException("клиент с id=" + id + " не найден"));
    }

    @Transactional(readOnly = true)
    public List<Member> listMembers(MemberType type, String namePart, Boolean canBook) {
        String part = namePart == null ? null : namePart.toLowerCase(Locale.ROOT);
        List<Member> result = new ArrayList<>();
        List<Member> visible = user.isAdmin() ? members.findAllOrdered() : members.findByOwnerOrderById(user.login());
        for (Member m : visible) {
            if (type != null && m.type() != type) continue;
            if (part != null && !m.getName().toLowerCase(Locale.ROOT).contains(part)) continue;
            if (canBook != null && m.canBook() != canBook) continue;
            result.add(m);
        }
        return result;
    }

    @Transactional
    public Member updateMember(int id, MemberType type, String name, Integer age) {
        Member member = lockMember(id);
        if (type != null && type != member.type()) {
            throw new InvalidDataException("тип абонемента изменить нельзя");
        }
        if (age == null) {
            throw new InvalidDataException("поле age обязательно");
        }
        member.update(name, age);
        return members.save(member);
    }

    @Transactional
    public void deleteMember(int id) {
        lockMember(id);
        for (Session s : sessions.findAllOrdered()) {
            if (s.isBooked(id)) {
                throw new RuleViolationException("нельзя удалить клиента, который записан на занятия");
            }
        }
        members.deleteById(id);
    }

    @Transactional
    public Session addSession(String name, Integer capacity) {
        return addSession(name, capacity, null);
    }

    @Transactional
    public Session addSession(String name, Integer capacity, String room) {
        requireAdmin();
        if (capacity == null) {
            throw new InvalidDataException("поле capacity обязательно");
        }
        return sessions.save(new Session(name, capacity, room));
    }

    @Transactional(readOnly = true)
    public Session getSession(int id) {
        return sessions.findById(id)
                .orElseThrow(() -> new NotFoundException("занятие с id=" + id + " не найдено"));
    }

    @Transactional(readOnly = true)
    public List<Session> listSessions(Boolean hasFreePlaces, String namePart) {
        String part = namePart == null ? null : namePart.toLowerCase(Locale.ROOT);
        List<Session> result = new ArrayList<>();
        for (Session s : sessions.findAllOrdered()) {
            if (hasFreePlaces != null && s.hasFreePlaces() != hasFreePlaces) continue;
            if (part != null && !s.getName().toLowerCase(Locale.ROOT).contains(part)) continue;
            result.add(s);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<SessionDetails> listSessionDetails(Boolean hasFreePlaces, String namePart) {
        return visibleDetails(listSessions(hasFreePlaces, namePart));
    }

    @Transactional(readOnly = true)
    public List<SessionDetails> visibleDetails(List<Session> found) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (Session s : found) {
            ids.addAll(s.getMemberIds());
        }
        Map<Integer, Member> byId = membersById(ids);
        List<SessionDetails> result = new ArrayList<>();
        for (Session s : found) {
            result.add(new SessionDetails(s, pick(byId, s.getMemberIds())));
        }
        return result;
    }

    @Transactional
    public Session updateSession(int id, String name, Integer capacity) {
        return updateSession(id, name, capacity, null);
    }

    @Transactional
    public Session updateSession(int id, String name, Integer capacity, String room) {
        requireAdmin();
        Session session = lockSession(id);
        if (capacity == null) {
            throw new InvalidDataException("поле capacity обязательно");
        }
        session.update(name, capacity, room);
        return sessions.save(session);
    }

    @Transactional
    public void deleteSession(int id) {
        requireAdmin();
        Session session = lockSession(id);
        if (!session.isEmpty()) {
            throw new RuleViolationException("нельзя удалить занятие, на которое кто-то записан");
        }
        sessions.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<Member> membersOf(int sessionId) {
        Session session = getSession(sessionId);
        List<Integer> ids = session.getMemberIds();
        return pick(membersById(ids), ids);
    }

    @Transactional(readOnly = true)
    public List<Session> sessionsOf(int memberId) {
        getMember(memberId);
        List<Session> result = new ArrayList<>();
        for (Session s : sessions.findAllOrdered()) {
            if (s.isBooked(memberId)) {
                result.add(s);
            }
        }
        return result;
    }

    @Transactional
    public Session book(int sessionId, Integer memberId) {
        Session session = lockSession(sessionId);
        if (memberId == null) {
            throw new InvalidDataException("поле memberId обязательно");
        }
        Member member = lockMember(memberId);
        enroll(session, member);
        sessions.save(session);
        members.save(member);
        return session;
    }

    @Transactional
    public Session cancel(int sessionId, Integer memberId) {
        Session session = lockSession(sessionId);
        if (memberId == null) {
            throw new InvalidDataException("поле memberId обязательно");
        }
        Member member = lockMember(memberId);
        withdraw(session, member);
        sessions.save(session);
        members.save(member);
        return session;
    }

    @Transactional
    public TransferResult transfer(int memberId, Integer fromSessionId, Integer toSessionId) {
        if (fromSessionId == null) {
            throw new InvalidDataException("поле fromSessionId обязательно");
        }
        if (toSessionId == null) {
            throw new InvalidDataException("поле toSessionId обязательно");
        }
        if (fromSessionId.equals(toSessionId)) {
            throw new InvalidDataException("занятия для перевода должны различаться");
        }
        int first = Math.min(fromSessionId, toSessionId);
        int second = Math.max(fromSessionId, toSessionId);
        Session firstSession = lockSession(first);
        Session secondSession = lockSession(second);
        Session from = fromSessionId == first ? firstSession : secondSession;
        Session to = fromSessionId == first ? secondSession : firstSession;
        Member member = lockMember(memberId);

        withdraw(from, member);
        sessions.save(from);
        members.save(member);

        enroll(to, member);
        sessions.save(to);
        members.save(member);

        return new TransferResult(from, to);
    }

    private Session lockSession(int id) {
        return sessions.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("занятие с id=" + id + " не найдено"));
    }

    private Member lockMember(int id) {
        return members.findByIdForUpdate(id)
                .filter(this::canAccess)
                .orElseThrow(() -> new NotFoundException("клиент с id=" + id + " не найден"));
    }

    private boolean canAccess(Member member) {
        return user.isAdmin() || user.login().equals(member.getOwner());
    }

    private void requireAdmin() {
        if (!user.isAdmin()) {
            throw new AccessDeniedException("Только администратор управляет расписанием");
        }
    }

    private void enroll(Session session, Member member) {
        if (!member.isAdult()) {
            throw new RuleViolationException("записаться на занятие можно с 18 лет");
        }
        if (session.isBooked(member.getId())) {
            throw new RuleViolationException("клиент уже записан на это занятие");
        }
        if (!session.hasFreePlaces()) {
            throw new RuleViolationException("на занятии нет свободных мест");
        }
        if (!member.canBook()) {
            throw new RuleViolationException("лимит занятий по абонементу исчерпан");
        }
        session.addMember(member.getId());
        member.registerVisit();
    }

    private void withdraw(Session session, Member member) {
        if (!session.isBooked(member.getId())) {
            throw new RuleViolationException("клиент не записан на это занятие");
        }
        member.cancelVisit();
        session.removeMember(member.getId());
    }

    private Map<Integer, Member> membersById(Collection<Integer> ids) {
        Map<Integer, Member> result = new HashMap<>();
        if (ids.isEmpty()) {
            return result;
        }
        for (Member m : members.findAllById(ids)) {
            if (canAccess(m)) result.put(m.getId(), m);
        }
        return result;
    }

    private static List<Member> pick(Map<Integer, Member> byId, List<Integer> ids) {
        List<Member> result = new ArrayList<>();
        for (Integer id : ids) {
            Member m = byId.get(id);
            if (m != null) {
                result.add(m);
            }
        }
        return result;
    }
}
