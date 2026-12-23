package app.repository;

import app.domain.Member;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryMemberRepository implements MemberRepository {

    private final Map<Integer, Member> storage = new LinkedHashMap<>();
    private int nextId = 1;

    @Override
    public <S extends Member> S save(S member) {
        if (member.getId() == null) {
            Ids.assign(member, nextId++);
        }
        storage.put(member.getId(), member);
        return member;
    }

    @Override
    public Optional<Member> findById(Integer id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Optional<Member> findByIdForUpdate(Integer id) {
        return findById(id);
    }

    @Override
    public List<Member> findAllOrdered() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public List<Member> findByOwnerOrderById(String owner) {
        return storage.values().stream().filter(m -> owner.equals(m.getOwner())).toList();
    }

    @Override
    public List<Member> findAllById(Iterable<Integer> ids) {
        List<Member> result = new ArrayList<>();
        for (Integer id : ids) {
            Member member = storage.get(id);
            if (member != null) {
                result.add(member);
            }
        }
        return result;
    }

    @Override
    public void deleteById(Integer id) {
        storage.remove(id);
    }
}
