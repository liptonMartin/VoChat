package com.lipton.chat.payloads;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.lipton.ws.models.WsPayload;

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
        @JsonInclude(JsonInclude.Include.NON_NULL) byte[] initializationVector
) implements WsPayload {
}
