package com.lipton.rabbit.payloads;

import java.util.UUID;

public record RabbitMessagePayload(
        UUID roomId,
        byte[] message,
        UUID senderId,
        String senderUsername,
        long createdAt,
        byte[] accumulationHash,
        boolean isFile,
        int currentChunk,
        int chunkCount
) implements RabbitPayload {
}
