package com.lipton.chat.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

@Entity
@Table(name = "rooms")
public class RoomEntity {

    @Id
    @Column(nullable = false, name = "room_id")
    private UUID roomId;

    @Column(nullable = false, name = "room_name", length = 255)
    private String roomName;

    protected RoomEntity() {
    }

    public RoomEntity(UUID roomId, String name) {
        this.roomId = roomId;
        this.roomName = name;
    }
}
