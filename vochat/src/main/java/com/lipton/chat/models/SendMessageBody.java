package com.lipton.chat.models;

import jakarta.validation.constraints.NotNull;

public record SendMessageBody(
        @NotNull byte[] message,
        @NotNull String filename,
        @NotNull long createdAt,
        @NotNull byte[] accumulationHash,
        @NotNull boolean isFile,
        @NotNull int currentChunk,
        @NotNull int chunkCount,
        byte[] initializationVector
) {
    public SendMessageBody(byte[] message, long createdAt, byte[] accumulationHash) {
        this(message, "", createdAt, accumulationHash, false, 1, 1, null);
    }
}
