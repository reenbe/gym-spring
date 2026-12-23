CREATE TABLE accounts (
    login VARCHAR(50) PRIMARY KEY CHECK (login ~ '^[a-z0-9_]{3,50}$'),
    password_hash VARCHAR(100),
    role VARCHAR(10) NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    CHECK (password_hash IS NOT NULL OR (login = 'admin' AND role = 'ADMIN'))
);

-- Пароль системного администратора задаётся при запуске приложения.
INSERT INTO accounts (login, role) VALUES ('admin', 'ADMIN');

ALTER TABLE members ADD COLUMN owner_login VARCHAR(50) REFERENCES accounts(login);
UPDATE members SET owner_login = 'admin';
ALTER TABLE members ALTER COLUMN owner_login SET NOT NULL;
CREATE INDEX idx_members_owner ON members(owner_login, id);
