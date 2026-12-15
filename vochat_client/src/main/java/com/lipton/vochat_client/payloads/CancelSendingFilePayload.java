package com.lipton.vochat_client.payloads;

import java.util.UUID;

public record CancelSendingFilePayload(
        UUID roomId,
        byte[] accumulationHash
) implements WsPayload {
}
