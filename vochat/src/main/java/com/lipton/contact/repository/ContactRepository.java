package com.lipton.contact.repository;

import com.lipton.contact.entites.ContactEntity;
import com.lipton.contact.entites.ContactPrimaryKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<ContactEntity, ContactPrimaryKey> {
}
