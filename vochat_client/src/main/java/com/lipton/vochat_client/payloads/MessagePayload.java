package com.lipton.vochat_client.payloads;

import com.lipton.vochat_client.dto.ChatMessageDto;

import java.util.UUID;

public record MessagePayload(
        UUID senderId, String senderUsername, byte[] message, long createdAt
) implements WsPayload {
    public ChatMessageDto toChatMessageDto(UUID roomId) {
        return new ChatMessageDto(roomId, message, senderUsername, createdAt);
    }

}
