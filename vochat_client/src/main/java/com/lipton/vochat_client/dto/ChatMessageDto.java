package com.lipton.vochat_client.dto;

import com.lipton.vochat_client.models.ChatMessage;

import java.util.Arrays;
import java.util.UUID;

public record ChatMessageDto(UUID roomId, byte[] message, String senderUsername, long createdAt) {
    public ChatMessage toChatMessage() {
        var messageString = Arrays.toString(message);
        return new ChatMessage(messageString, senderUsername, createdAt);
    }

}
