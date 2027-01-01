package app.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "sessions")
public class Session {

    public static final String DEFAULT_ROOM = "Основной зал";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private String room;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "bookings", joinColumns = @JoinColumn(name = "session_id"))
    @Column(name = "member_id", nullable = false)
    private Set<Integer> memberIds = new LinkedHashSet<>();

    protected Session() {
    }

    public Session(String name, int capacity) {
        this(name, capacity, null);
    }

    public Session(String name, int capacity, String room) {
        checkName(name);
        checkCapacity(capacity);
        this.name = name.trim();
        this.capacity = capacity;
        this.room = normalizeRoom(room);
    }

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getRoom() {
        return room;
    }

    public void update(String name, int capacity) {
        update(name, capacity, null);
    }

    public void update(String name, int capacity, String room) {
        checkName(name);
        checkCapacity(capacity);
        String newRoom = room == null ? this.room : normalizeRoom(room);
        if (capacity < memberIds.size()) {
            throw new RuleViolationException("Нельзя сделать мест меньше, чем уже записано клиентов");
        }
        this.name = name.trim();
        this.capacity = capacity;
        this.room = newRoom;
    }

    public List<Integer> getMemberIds() {
        List<Integer> sorted = new ArrayList<>(memberIds);
        sorted.sort(null);
        return sorted;
    }

    public int getFreePlaces() {
        return capacity - memberIds.size();
    }

    public boolean hasFreePlaces() {
        return getFreePlaces() > 0;
    }

    public boolean isBooked(int memberId) {
        return memberIds.contains(memberId);
    }

    public boolean isEmpty() {
        return memberIds.isEmpty();
    }

    public void addMember(int memberId) {
        if (isBooked(memberId)) {
            throw new RuleViolationException("Клиент уже записан на это занятие");
        }
        if (!hasFreePlaces()) {
            throw new RuleViolationException("На занятии нет свободных мест");
        }
        memberIds.add(memberId);
    }

    public void removeMember(int memberId) {
        boolean removed = memberIds.remove(memberId);
        if (!removed) {
            throw new RuleViolationException("Клиент не записан на это занятие");
        }
    }

    private static void checkName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Название занятия не может быть пустым");
        }
    }

    private static String normalizeRoom(String room) {
        if (room == null) {
            return DEFAULT_ROOM;
        }
        if (room.isBlank()) {
            throw new InvalidDataException("Название зала не может быть пустым");
        }
        return room.trim();
    }

    private static void checkCapacity(int capacity) {
        if (capacity < 1 || capacity > 500) {
            throw new InvalidDataException("Вместимость должна быть от 1 до 500");
        }
    }
}
