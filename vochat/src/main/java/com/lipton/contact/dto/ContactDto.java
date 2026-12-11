package com.lipton.contact.dto;

import com.lipton.contact.entites.ContactStatus;

import java.util.UUID;

public record ContactDto(
        UUID inviterId, String inviterUsername, UUID inviteeId, String inviteeUsername, ContactStatus status
) {}
