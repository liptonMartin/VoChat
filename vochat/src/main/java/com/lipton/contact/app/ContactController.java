package com.lipton.contact.app;

import com.lipton.contact.body.InviteContactBody;
import com.lipton.contact.dto.ContactDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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
        var user1Id = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var user2Id = body.userId();
        var contactDto = contactHandle.inviteUser(UUID.fromString(user1Id), user2Id);

        return ResponseEntity.status(HttpStatus.CREATED).body(contactDto);
    }



}