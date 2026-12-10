package com.lipton.vochat_client.payloads;

import java.util.UUID;

public record UserOnlinePayload(UUID userId) implements WsPayload {
}
