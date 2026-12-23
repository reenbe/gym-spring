package app.repository;

import app.domain.Member;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends Repository<Member, Integer> {

    <S extends Member> S save(S member);

    Optional<Member> findById(Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(@Param("id") Integer id);

    @Query("select m from Member m order by m.id")
    List<Member> findAllOrdered();

    List<Member> findByOwnerOrderById(String owner);

    List<Member> findAllById(Iterable<Integer> ids);

    void deleteById(Integer id);
}
