package com.lipton.vochat_client.payloads;

import java.util.UUID;

public record AcceptRoomPayload(UUID roomId, String powPartnerNumber, String mod) implements WsPayload {
}
