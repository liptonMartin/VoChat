package com.lipton.chat.payloads;

import com.lipton.ws.models.WsPayload;

import java.util.UUID;

public record MessagePayload(
        UUID senderId, String senderUsername, byte[] message, long createdAt
) implements WsPayload {
}
