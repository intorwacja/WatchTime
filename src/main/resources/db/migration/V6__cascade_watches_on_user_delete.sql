ALTER TABLE watches
    DROP CONSTRAINT fk_watches_on_user;

ALTER TABLE watches
    ADD CONSTRAINT fk_watches_on_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
