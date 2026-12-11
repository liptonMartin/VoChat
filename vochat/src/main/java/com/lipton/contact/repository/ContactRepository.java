package com.lipton.contact.repository;

import com.lipton.contact.entites.ContactEntity;
import com.lipton.contact.entites.ContactPrimaryKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface ContactRepository extends JpaRepository<ContactEntity, ContactPrimaryKey> {

    @Modifying
    @Query("INSERT INTO ContactEntity (user1Id, user2Id) VALUES (:user1Id, :user2Id) ON CONFLICT DO NOTHING")
    int saveNewContact(@Param("user1Id") UUID user1Id, @Param("user2Id") UUID user2Id);
}
