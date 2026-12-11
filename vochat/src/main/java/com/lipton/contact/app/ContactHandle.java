package com.lipton.contact.app;


import com.lipton.auth.entities.UserEntity;
import com.lipton.auth.repository.UserRepository;
import com.lipton.contact.dto.ContactDto;
import com.lipton.contact.entites.ContactStatus;
import com.lipton.contact.repository.ContactRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ContactHandle {

    private final ContactRepository contactRepository;
    private final UserRepository userRepository;

    @Transactional
    public ContactDto inviteUser(UUID inviterId, UUID inviteeId) {
        if (inviterId.equals(inviteeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot invite yourself");
        }

        var usersById = userRepository.findAllById(List.of(inviterId, inviteeId))
                .stream()
                .collect(Collectors.toMap(UserEntity::getUserId, Function.identity()));

        var inviter = usersById.get(inviterId);
        if (inviter == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inviter no longer exists");
        }

        var invitee = usersById.get(inviteeId);
        if (invitee == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invited user not found");
        }

        if (contactRepository.saveNewContact(inviterId, inviteeId) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contact already exists");
        }

        return new ContactDto(
                inviterId, inviter.getUsername(),
                inviteeId, invitee.getUsername(),
                ContactStatus.PENDING
        );
    }

    @Transactional
    public ContactDto acceptInvitation(UUID inviterId, UUID inviteeId) {
        if (inviterId.equals(inviteeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot accept invite yourself");
        }

        var usersById = userRepository.findAllById(List.of(inviterId, inviteeId))
                .stream()
                .collect(Collectors.toMap(UserEntity::getUserId, Function.identity()));

        var inviter = usersById.get(inviterId);
        if (inviter == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inviter no longer exists");
        }

        var invitee = usersById.get(inviteeId);
        if (invitee == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invited user not found");
        }

        if (contactRepository.acceptContact(inviterId, inviteeId) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contact already accepted or invitation not found");
        }

        return new ContactDto(
                inviterId, inviter.getUsername(),
                inviteeId, invitee.getUsername(),
                ContactStatus.ACCEPTED
        );
    }


    @Transactional
    public void declineInvitation(UUID inviterId, UUID inviteeId) {
        if (inviterId.equals(inviteeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot decline invite yourself");
        }

        if (contactRepository.declineContact(inviterId, inviteeId) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contact already declined or invitation not found");
        }
    }

    @Transactional
    public void deleteContact(UUID userId, UUID deleteUserId) {
        if (userId.equals(deleteUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete contact yourself");
        }

        if (contactRepository.deleteContact(userId, deleteUserId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found");
        }
    }

    public List<ContactDto> listContact(UUID userId) {
        return contactRepository.findAllContacts(userId);
    }
}
