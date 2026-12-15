package com.lipton.vochat_client.bodies;

public record CancelSendingFileBody(
        byte[] accumulationHash
) {
}
