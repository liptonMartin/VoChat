package com.lipton.chat.payloads;

import com.lipton.ws.models.WsPayload;

import java.util.UUID;

public record AcceptRoomPayload(UUID roomId, String powPartnerNumber, String mod) implements WsPayload {
}
