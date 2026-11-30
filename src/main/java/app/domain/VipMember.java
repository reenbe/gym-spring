package app.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("VIP")
public class VipMember extends Member {

    protected VipMember() {
    }

    public VipMember(String name, int age) {
        super(name, age);
    }

    @Override
    public boolean canBook() {
        return true;
    }

    @Override
    public void registerVisit() {
        visits++;
    }

    @Override
    public void cancelVisit() {
        if (visits == 0) {
            throw new RuleViolationException("Невозможно отменить посещение, так как оно не было зарегистрировано");
        }
        visits--;
    }

    @Override
    public MemberType type() {
        return MemberType.VIP;
    }
}
