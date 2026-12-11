package com.lipton.contact.entites;

import com.lipton.auth.entities.UserEntity;
import com.lipton.contact.dto.ContactDto;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_1_id",
            insertable = false,
            updatable = false
    )
    private UserEntity user1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_2_id",
            insertable = false,
            updatable = false
    )
    private UserEntity user2;

    protected ContactEntity() {}

    public ContactEntity(UUID user1Id, UUID user2Id) {
        this.user1Id = user1Id;
        this.user2Id = user2Id;
    }

    public ContactDto toDto() {
        return new ContactDto(user1Id, user1.getUsername(), user2Id, user2.getUsername(), status);
    }
}
