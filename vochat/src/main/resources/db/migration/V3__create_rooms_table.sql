CREATE TABLE rooms (
    room_id UUID PRIMARY KEY,
    room_name VARCHAR(255) NOT NULL
);

CREATE TABLE rooms_users (
    room_id UUID NOT NULL,
    user_id UUID NOT NULL,

    CONSTRAINT pk_rooms_users PRIMARY KEY(room_id, user_id),
    CONSTRAINT fk_room FOREIGN KEY (room_id) REFERENCES rooms(room_id) ON DELETE RESTRICT,
    CONSTRAINT fk_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE RESTRICT
);

CREATE INDEX idx_rooms_users_user ON rooms_users(user_id);
