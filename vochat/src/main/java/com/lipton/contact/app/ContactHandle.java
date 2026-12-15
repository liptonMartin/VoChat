package com.lipton.contact.app;


import com.lipton.auth.entities.UserEntity;
import com.lipton.auth.repository.UserRepository;
import com.lipton.contact.dto.ContactDto;
import com.lipton.contact.entites.ContactStatus;
import com.lipton.contact.repository.ContactRepository;
import com.lipton.ws.app.ChatWebSocketHandler;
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
    private final ChatWebSocketHandler wsHandler;

    @Transactional
    public ContactDto inviteUser(UUID inviterId, UUID inviteeId) {
        if (inviterId.equals(inviteeId)) {
            log.warn("User {} tried to invite themselves", inviterId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot invite yourself");
        }

        var usersById = userRepository.findAllById(List.of(inviterId, inviteeId))
                .stream()
                .collect(Collectors.toMap(UserEntity::getUserId, Function.identity()));

        var inviter = usersById.get(inviterId);
        if (inviter == null) {
            log.warn("Cannot create a contact invitation because signed-in user {} no longer exists", inviterId);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inviter no longer exists");
        }

        var invitee = usersById.get(inviteeId);
        if (invitee == null) {
            log.warn("User {} tried to invite user {}, who does not exist", inviterId, inviteeId);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invited user not found");
        }

        if (contactRepository.saveNewContact(inviterId, inviteeId) == 0) {
            log.warn("User {} tried to invite user {}, but an invitation or contact already exists", inviterId, inviteeId);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contact already exists");
        }

        log.info("User {} created a contact invitation for user {}", inviterId, inviteeId);
        return new ContactDto(
                inviterId, inviter.getUsername(),
                inviteeId, invitee.getUsername(),
                ContactStatus.PENDING
        );
    }

    @Transactional
    public ContactDto acceptInvitation(UUID inviterId, UUID inviteeId) {
        if (inviterId.equals(inviteeId)) {
            log.warn("User {} tried to accept a contact invitation from themselves", inviteeId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot accept invite yourself");
        }

        var usersById = userRepository.findAllById(List.of(inviterId, inviteeId))
                .stream()
                .collect(Collectors.toMap(UserEntity::getUserId, Function.identity()));

        var inviter = usersById.get(inviterId);
        if (inviter == null) {
            log.warn("User {} tried to accept a contact invitation from user {}, who no longer exists", inviteeId, inviterId);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inviter no longer exists");
        }

        var invitee = usersById.get(inviteeId);
        if (invitee == null) {
            log.warn("Cannot accept a contact invitation because signed-in user {} no longer exists", inviteeId);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invited user not found");
        }

        if (contactRepository.acceptContact(inviterId, inviteeId) == 0) {
            log.warn("User {} tried to accept an invitation from user {}, but no invitation is pending", inviteeId, inviterId);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contact already accepted or invitation not found");
        }

        log.info("User {} accepted a contact invitation from user {}", inviteeId, inviterId);
        return new ContactDto(
                inviterId, inviter.getUsername(),
                inviteeId, invitee.getUsername(),
                ContactStatus.ACCEPTED
        );
    }


    @Transactional
    public void declineInvitation(UUID inviterId, UUID inviteeId) {
        if (inviterId.equals(inviteeId)) {
            log.warn("User {} tried to decline a contact invitation from themselves", inviteeId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot decline invite yourself");
        }

        if (contactRepository.declineContact(inviterId, inviteeId) == 0) {
            log.warn("User {} tried to decline an invitation from user {}, but no invitation is pending", inviteeId, inviterId);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contact already declined or invitation not found");
        }

        log.info("User {} declined a contact invitation from user {}", inviteeId, inviterId);
    }

    @Transactional
    public void deleteContact(UUID userId, UUID deleteUserId) {
        if (userId.equals(deleteUserId)) {
            log.warn("User {} tried to remove themselves from their contacts", userId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete contact yourself");
        }

        if (contactRepository.deleteContact(userId, deleteUserId) == 0) {
            log.warn("User {} tried to remove user {} from their contacts, but no accepted contact exists", userId, deleteUserId);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found");
        }

        log.info("User {} removed user {} from their contacts", userId, deleteUserId);
    }

    public List<ContactDto> listContact(UUID userId) {
        var contacts = contactRepository.findAllContacts(userId);
        log.info("Loaded the contact list for user {} ({} entries)", userId, contacts.size());
        return contacts.stream().map(contact -> new ContactDto(
                contact.inviterId(), contact.inviterUsername(), contact.inviteeId(), contact.inviteeUsername(),
                contact.status(),
                contact.status() == ContactStatus.ACCEPTED && wsHandler.isUserOnline(contact.peerId(userId))
        )).toList();
    }
}
