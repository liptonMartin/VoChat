package com.lipton.vochat_client.bodies;

public record SendMessageBody(
        byte[] message,
        String filename,
        long createdAt,
        byte[] accumulationHash,
        boolean isFile,
        long currentChunk,
        long chunkCount,
        byte[] initializationVector
) {
    public SendMessageBody(byte[] message, long createdAt, byte[] accumulationHash, byte[] initializationVector) {
        this(message, "", createdAt, accumulationHash, false, 1, 1, initializationVector);
    }
}
