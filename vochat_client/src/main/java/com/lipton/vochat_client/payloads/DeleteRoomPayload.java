package com.lipton.vochat_client.payloads;

import java.util.UUID;

public record DeleteRoomPayload(UUID roomId, UUID deletedBy) implements WsPayload {
}
