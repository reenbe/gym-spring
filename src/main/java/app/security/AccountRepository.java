package app.security;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface AccountRepository extends Repository<Account, String> {
    Optional<Account> findById(String login);

    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO accounts (login, password_hash, role)
            VALUES (:login, :hash, 'USER') ON CONFLICT (login) DO NOTHING
            """, nativeQuery = true)
    int register(String login, String hash);
}
