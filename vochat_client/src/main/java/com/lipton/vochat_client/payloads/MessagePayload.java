package com.lipton.vochat_client.payloads;

import java.util.UUID;

public record MessagePayload(
        UUID roomId,
        UUID senderId,
        String senderUsername,
        byte[] message,
        long createdAt,
        byte[] accumulationHash,
        boolean isFile,
        int currentChunk,
        int chunkCount
) implements WsPayload {}
