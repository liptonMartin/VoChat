package com.lipton.contact.app;

import com.lipton.contact.body.DeleteContactBody;
import com.lipton.contact.body.InviteContactBody;
import com.lipton.contact.body.ProcessInvitationBody;
import com.lipton.contact.dto.ContactDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("api/contact")
@RequiredArgsConstructor
public class ContactController {
    private final ContactHandle contactHandle;

    @PostMapping("/invite")
    public ResponseEntity<ContactDto> inviteUser(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody InviteContactBody body
    ) {
        var inviterIdString = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var inviteeId = body.inviteeId();
        var contactDto = contactHandle.inviteUser(UUID.fromString(inviterIdString), inviteeId);

        return ResponseEntity.status(HttpStatus.CREATED).body(contactDto);
    }

    @PostMapping("/invite/accept")
    public ResponseEntity<ContactDto> acceptInvitation(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProcessInvitationBody body
    ) {
        var inviteeIdString = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var inviterId = body.inviterId();
        var contactDto = contactHandle.acceptInvitation(inviterId, UUID.fromString(inviteeIdString));

        return ResponseEntity.status(HttpStatus.OK).body(contactDto);
    }

    @PostMapping("/invite/decline")
    public ResponseEntity<Void> declineInvitation(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProcessInvitationBody body
    ) {
        var inviteeIdString = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var inviterId = body.inviterId();
        contactHandle.declineInvitation(inviterId, UUID.fromString(inviteeIdString));

        return ResponseEntity.status(HttpStatus.OK).build();
    }

    @PostMapping("/delete")
    public ResponseEntity<Void> deleteContact(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DeleteContactBody body
    ) {
        var userIdString = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var deleteUserId = body.userId();
        contactHandle.deleteContact(UUID.fromString(userIdString), deleteUserId);

        return ResponseEntity.status(HttpStatus.OK).build();
    }

    @GetMapping("/list")
    public ResponseEntity<List<ContactDto>> listContacts(@AuthenticationPrincipal Jwt jwt) {
        var userIdString = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var listContactDto = contactHandle.listContact(UUID.fromString(userIdString));

        return ResponseEntity.status(HttpStatus.OK).body(listContactDto);
    }

}