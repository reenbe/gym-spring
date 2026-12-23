package app.repository;

import app.domain.Session;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemorySessionRepository implements SessionRepository {

    private final Map<Integer, Session> storage = new LinkedHashMap<>();
    private int nextId = 1;

    @Override
    public <S extends Session> S save(S session) {
        if (session.getId() == null) {
            Ids.assign(session, nextId++);
        }
        storage.put(session.getId(), session);
        return session;
    }

    @Override
    public Optional<Session> findById(Integer id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Optional<Session> findByIdForUpdate(Integer id) {
        return findById(id);
    }

    @Override
    public List<Session> findAllOrdered() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public void deleteById(Integer id) {
        storage.remove(id);
    }
}
