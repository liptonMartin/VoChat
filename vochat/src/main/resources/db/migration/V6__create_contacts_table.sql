BEGIN;

CREATE TABLE contacts (
    inviter_id UUID NOT NULL,
    invitee_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',

    CONSTRAINT pk_contacts PRIMARY KEY (inviter_id, invitee_id),
    CONSTRAINT fk_contacts_user_1 FOREIGN KEY(inviter_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT fk_contacts_user_2 FOREIGN KEY(invitee_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT chk_status CHECK (status IN ('PENDING', 'ACCEPTED')),
    CONSTRAINT chk_contacts_different_users CHECK (inviter_id <> invitee_id)
);

CREATE UNIQUE INDEX uq_contacts_pair ON contacts (
    LEAST(inviter_id, invitee_id),
    GREATEST(inviter_id, invitee_id)
);


CREATE INDEX idx_contacts_user_2 ON contacts(invitee_id);

COMMIT;