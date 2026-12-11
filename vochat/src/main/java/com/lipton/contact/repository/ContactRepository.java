package com.lipton.contact.repository;

import com.lipton.contact.dto.ContactDto;
import com.lipton.contact.entites.ContactEntity;
import com.lipton.contact.entites.ContactPrimaryKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ContactRepository extends JpaRepository<ContactEntity, ContactPrimaryKey> {

    @Modifying
    @Query("INSERT INTO ContactEntity (inviterId, inviteeId) VALUES (:inviterId, :inviteeId) ON CONFLICT DO NOTHING")
    int saveNewContact(@Param("inviterId") UUID inviterId, @Param("inviteeId") UUID inviteeId);

    @Modifying
    @Query("""
            UPDATE ContactEntity c
            SET c.status = ACCEPTED
            WHERE c.inviterId = :inviterId
                AND c.inviteeId = :inviteeId
                AND c.status = 'PENDING'
            """)
    int acceptContact(@Param("inviterId") UUID inviterId, @Param("inviteeId") UUID inviteeId);

    @Modifying
    @Query("""
            DELETE ContactEntity c
            WHERE c.inviterId = :inviterId
                AND c.inviteeId = :inviteeId
                AND c.status = 'PENDING'
            """)
    int declineContact(@Param("inviterId") UUID inviterId, @Param("inviteeId") UUID inviteeId);

    @Modifying
    @Query("""
            DELETE ContactEntity c
            WHERE (
                        (c.inviterId = :userId AND c.inviteeId = :deletingUserId)
                        OR (c.inviterId = :deletingUserId AND c.inviteeId = :userId)
                )
                AND c.status = 'ACCEPTED'
            """)
    int deleteContact(@Param("userId") UUID userId, @Param("deletingUserId") UUID deletingUserId);

    @Query("""
            SELECT new com.lipton.contact.dto.ContactDto(
                        c.inviterId,
                        inviter.username,
                        c.inviteeId,
                        invitee.username,
                        c.status
            )
            FROM ContactEntity c
            JOIN c.inviter inviter
            JOIN c.invitee invitee
            WHERE c.inviterId =:userId
                OR c.inviteeId =:userId
            """)
    List<ContactDto> findAllContacts(@Param("userId") UUID userId);
}
