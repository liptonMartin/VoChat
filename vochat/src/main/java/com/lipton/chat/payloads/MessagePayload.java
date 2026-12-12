package com.lipton.chat.payloads;

import com.lipton.ws.models.WsPayload;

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
) implements WsPayload {
}
