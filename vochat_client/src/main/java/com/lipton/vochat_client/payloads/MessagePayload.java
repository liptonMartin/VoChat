package com.lipton.vochat_client.payloads;

import java.util.UUID;

public record MessagePayload(
        UUID roomId,
        UUID senderId,
        String senderUsername,
        String filename,
        byte[] message,
        long createdAt,
        byte[] accumulationHash,
        boolean isFile,
        int currentChunk,
        int chunkCount,
        byte[] initializationVector
) implements WsPayload {}
