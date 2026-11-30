BEGIN;

DROP TABLE rooms_users;

ALTER TABLE rooms
DROP COLUMN room_name;

ALTER TABLE rooms
    ADD COLUMN creatorId UUID NOT NULL CONSTRAINT fk_rooms_creator REFERENCES users(user_id),
    ADD COLUMN partnerId UUID NOT NULL CONSTRAINT fk_rooms_partner REFERENCES users(user_id),
    ADD COLUMN powNumber VARCHAR(1024) NOT NULL,
    ADD COLUMN root VARCHAR(1024) NOT NULL,
    ADD COLUMN mod VARCHAR(1024) NOT NULL,
    ADD COLUMN partnerPowNumber VARCHAR(1024);

COMMIT;
