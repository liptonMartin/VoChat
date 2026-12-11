BEGIN;

CREATE TABLE contacts (
    user_1_id UUID NOT NULL,
    user_2_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',

    CONSTRAINT pk_contacts PRIMARY KEY (user_1_id, user_2_id),
    CONSTRAINT fk_contacts_user_1 FOREIGN KEY(user_1_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT fk_contacts_user_2 FOREIGN KEY(user_2_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT chk_status CHECK (status IN ('PENDING', 'ACCEPTED')),
    CONSTRAINT chk_contacts_different_users CHECK (user_1_id <> user_2_id),
);

CREATE UNIQUE INDEX uq_contacts_pair ON contacts (
    LEAST(user_1_id, user_2_id),
    GREATEST(user_1_id, user_2_id)
);


CREATE INDEX idx_contacts_user_2 ON contacts(user_2_id);

COMMIT;