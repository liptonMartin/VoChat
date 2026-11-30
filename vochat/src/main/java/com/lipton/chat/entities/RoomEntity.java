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

    @Column(nullable = false, name = "creatorId")
    private UUID creatorId;

    @Column(nullable = false, name = "partnerId")
    private UUID partnerId;

    @Column(nullable = false, name = "powNumber", length = 1024)
    private String powNumber;

    @Column(nullable = false, name = "root", length = 1024)
    private String root;

    @Column(nullable = false, name = "mod", length = 1024)
    private String mod;

    @Column(name = "partnerPowNumber", length = 1024)
    private String partnerPowNumber;

    protected RoomEntity() {
    }

    public RoomEntity(
            UUID roomId, UUID creatorId, UUID partnerId, String powNumber, String root, String mod, String partnerPowNumber
    ) {
        this(roomId, creatorId, partnerId, powNumber, root, mod);
        this.partnerPowNumber = partnerPowNumber;
    }

    public RoomEntity(
            UUID roomId, UUID creatorId, UUID partnerId, String powNumber, String root, String mod
    ) {
        this.roomId = roomId;
        this.creatorId = creatorId;
        this.partnerId = partnerId;
        this.powNumber = powNumber;
        this.root = root;
        this.mod = mod;
    }
}
