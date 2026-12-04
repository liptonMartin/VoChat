package com.lipton.chat.models;

import java.util.UUID;

public record ChatMessageDto(UUID roomId, byte[] message, String senderUsername, long createdAt) {
}
