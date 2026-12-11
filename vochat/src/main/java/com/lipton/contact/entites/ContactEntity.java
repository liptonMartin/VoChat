package com.lipton.contact.entites;

import com.lipton.auth.entities.UserEntity;
import jakarta.persistence.*;
import lombok.Getter;

import java.util.UUID;

@Entity
@Table(name = "contacts")
@IdClass(ContactPrimaryKey.class)
public class ContactEntity {

    @Id
    @Column(name = "inviter_id")
    @Getter
    private UUID inviterId;

    @Id
    @Column(name = "invitee_id")
    @Getter
    private UUID inviteeId;

    @Getter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ContactStatus status = ContactStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "inviter_id",
            insertable = false,
            updatable = false
    )
    private UserEntity inviter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "invitee_id",
            insertable = false,
            updatable = false
    )
    private UserEntity invitee;

    protected ContactEntity() {}
}
