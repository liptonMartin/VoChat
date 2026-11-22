package com.lipton.chat.entities;

import com.lipton.auth.entities.UserEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "rooms_users")
public class RoomUserEntity {

    @EmbeddedId
    private RoomUserId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("roomId")
    @JoinColumn(
            name = "room_id",
            referencedColumnName = "room_id",
            foreignKey = @ForeignKey(name = "fk_room"),
            nullable = false
    )
    private RoomEntity room;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(
            name = "user_id",
            referencedColumnName = "user_id",
            foreignKey = @ForeignKey(name = "fk_user"),
            nullable = false
    )
    private UserEntity user;

    protected RoomUserEntity() {
    }
}
