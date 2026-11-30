package app.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("GOLD")
public class GoldMember extends LimitedMember {

    protected GoldMember() {
    }

    public GoldMember(String name, int age) {
        super(name, age);
    }

    @Override
    protected int limit() {
        return 12;
    }

    @Override
    public MemberType type() {
        return MemberType.GOLD;
    }
}
