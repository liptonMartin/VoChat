package com.lipton.vochat_client.bodies;

public record SendMessageBody(
        byte[] message,
        long createdAt,
        byte[] accumulationHash,
        boolean isFile,
        int currentChunk,
        int chunkCount
) {
    public SendMessageBody(byte[] message, long createdAt, byte[] accumulationHash) {
        this(message, createdAt, accumulationHash, false, 1, 1);
    }
}
