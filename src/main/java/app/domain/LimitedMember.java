package app.domain;

import jakarta.persistence.Entity;

@Entity
public abstract class LimitedMember extends Member {

    protected LimitedMember() {
    }

    protected LimitedMember(String name, int age) {
        super(name, age);
    }

    protected abstract int limit();

    public int remainingVisits() {
        return limit() - visits;
    }

    @Override
    public boolean canBook() {
        return visits < limit();
    }

    @Override
    public void registerVisit() {
        if (!canBook()) {
            throw new RuleViolationException("Невозможно записаться: лимит посещений исчерпан");
        }
        visits++;
    }

    @Override
    public void cancelVisit() {
        if (visits == 0) {
            throw new RuleViolationException("Невозможно отменить посещение, так как оно не было зарегистрировано");
        }
        visits--;
    }
}
