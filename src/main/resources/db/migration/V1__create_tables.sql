CREATE TABLE members (
    id     INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type   VARCHAR(10)  NOT NULL CHECK (type IN ('REGULAR', 'VIP', 'SILVER', 'GOLD')),
    name   VARCHAR(255) NOT NULL,
    age    INTEGER      NOT NULL CHECK (age BETWEEN 18 AND 120),
    visits INTEGER      NOT NULL DEFAULT 0 CHECK (visits >= 0)
);

CREATE TABLE sessions (
    id       INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name     VARCHAR(255) NOT NULL,
    capacity INTEGER      NOT NULL CHECK (capacity BETWEEN 1 AND 500)
);

-- запись клиента на занятие (связь «многие ко многим»)
CREATE TABLE bookings (
    id         INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    session_id INTEGER NOT NULL REFERENCES sessions (id) ON DELETE RESTRICT,
    member_id  INTEGER NOT NULL REFERENCES members (id) ON DELETE RESTRICT,
    CONSTRAINT uq_bookings_session_member UNIQUE (session_id, member_id)
);

CREATE INDEX idx_bookings_member ON bookings (member_id);
