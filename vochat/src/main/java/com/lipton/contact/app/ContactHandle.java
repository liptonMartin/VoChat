package com.lipton.contact.app;


import com.lipton.contact.dto.ContactDto;
import com.lipton.contact.entites.ContactEntity;
import com.lipton.contact.repository.ContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ContactHandle {

    private final ContactRepository contactRepository;

    public ContactDto inviteUser(UUID user1Id, UUID user2Id) {
        if (user1Id.equals(user2Id))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot invite yourself");

        var contactEntity = new ContactEntity(user1Id, user2Id);
        contactRepository.save(contactEntity);

        return contactEntity.toDto();
    }
}
