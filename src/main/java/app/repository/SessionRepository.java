package app.repository;

import app.domain.Session;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SessionRepository extends Repository<Session, Integer> {

    <S extends Session> S save(S session);

    Optional<Session> findById(Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Session s where s.id = :id")
    Optional<Session> findByIdForUpdate(@Param("id") Integer id);

    @Query("select s from Session s left join fetch s.memberIds order by s.id")
    List<Session> findAllOrdered();

    void deleteById(Integer id);
}
