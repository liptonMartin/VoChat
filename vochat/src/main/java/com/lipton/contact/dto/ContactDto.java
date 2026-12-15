package com.lipton.contact.dto;

import com.lipton.contact.entites.ContactStatus;

import java.util.UUID;

public record ContactDto(
        UUID inviterId, String inviterUsername, UUID inviteeId, String inviteeUsername, ContactStatus status,
        boolean online
) {
    public ContactDto(
            UUID inviterId, String inviterUsername, UUID inviteeId, String inviteeUsername, ContactStatus status
    ) {
        this(inviterId, inviterUsername, inviteeId, inviteeUsername, status, false);
    }

    public UUID peerId(UUID userId) {
        return userId.equals(inviterId) ? inviteeId : inviterId;
    }
}
