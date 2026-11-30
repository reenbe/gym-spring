package app.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("SILVER")
public class SilverMember extends LimitedMember {

    protected SilverMember() {
    }

    public SilverMember(String name, int age) {
        super(name, age);
    }

    @Override
    protected int limit() {
        return 8;
    }

    @Override
    public MemberType type() {
        return MemberType.SILVER;
    }
}
