package com.lipton.contact.dto;

import com.lipton.contact.entites.ContactStatus;

import java.util.UUID;

public record ContactDto(UUID user1Id, String username1, UUID user2Id, String username2, ContactStatus status) {}
