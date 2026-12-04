package app.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("REGULAR")
public class RegularMember extends Member {

    protected RegularMember() {
    }

    public RegularMember(String name, int age) {
        super(name, age);
    }

    @Override
    public boolean canBook() {
        return true;
    }

    @Override
    public MemberType type() {
        return MemberType.REGULAR;
    }
}
