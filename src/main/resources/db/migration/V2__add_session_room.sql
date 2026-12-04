ALTER TABLE sessions
    ADD COLUMN room VARCHAR(100) NOT NULL DEFAULT 'Основной зал';

ALTER TABLE sessions
    ADD CONSTRAINT ck_sessions_room_not_blank CHECK (btrim(room) <> '');
