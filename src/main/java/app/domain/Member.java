package app.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

@Entity
@Table(name = "members")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "type")
public abstract class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;

    @Column(name = "owner_login", nullable = false, updatable = false)
    private String owner;

    public void assignOwner(String login) {
        if (owner != null || login == null || login.isBlank()) {
            throw new InvalidDataException("некорректный владелец");
        }
        owner = login;
    }

    public String getOwner() {
        return owner;
    }

    @Column(nullable = false)
    private int age;

    @Column(nullable = false)
    protected int visits;

    private static void checkAge(int age) {
        if (age < 18 || age > 120) {
            throw new InvalidDataException("возраст должен быть от 18 до 120");
        }
    }

    private static void checkName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("имя клиента не может быть пустым");
        }
    }

    protected Member() {
    }

    protected Member(String name, int age) {
        checkName(name);
        checkAge(age);
        this.name = name.trim();
        this.age = age;
    }

    public void update(String name, int age) {
        checkName(name);
        checkAge(age);
        this.name = name.trim();
        this.age = age;
    }

    public boolean isAdult() {
        return age >= 18;
    }

    public void registerVisit() {
    }

    public void cancelVisit() {
    }

    public abstract boolean canBook();

    public abstract MemberType type();

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public int getVisits() {
        return visits;
    }
}
