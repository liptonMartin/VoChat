package com.lipton.rabbit.payloads;

import java.util.UUID;

public record RabbitMessagePayload(
        UUID roomId,
        byte[] message,
        UUID senderId,
        String senderUsername,
        String filename,
        long createdAt,
        byte[] accumulationHash,
        boolean isFile,
        int currentChunk,
        int chunkCount,
        byte[] initializationVector
) implements RabbitPayload {
}
