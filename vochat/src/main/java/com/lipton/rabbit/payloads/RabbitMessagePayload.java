package com.lipton.rabbit.payloads;

import java.util.UUID;

public record RabbitMessagePayload(
        byte[] message, UUID senderId, String senderUsername, long createdAt
) implements RabbitPayload {
}
