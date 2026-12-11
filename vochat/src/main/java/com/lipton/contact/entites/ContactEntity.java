package com.lipton.contact.entites;

import jakarta.persistence.*;
import lombok.Getter;

import java.util.UUID;

@Entity
@Table(name = "contacts")
@IdClass(ContactPrimaryKey.class)
public class ContactEntity {

    @Id
    @Column(name = "user_1_id")
    @Getter
    private UUID user1Id;

    @Id
    @Column(name = "user_2_id")
    @Getter
    private UUID user2Id;

    @Getter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ContactStatus status = ContactStatus.PENDING;

    protected ContactEntity() {}

    public ContactEntity(UUID user1Id, UUID user2Id) {
        this.user1Id = user1Id;
        this.user2Id = user2Id;
    }
}
