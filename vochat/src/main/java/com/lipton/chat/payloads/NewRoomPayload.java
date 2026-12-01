package com.lipton.chat.payloads;

import com.lipton.ws.models.WsPayload;

import java.math.BigInteger;
import java.util.UUID;

public record NewRoomPayload(
        UUID roomId, UUID creatorId, BigInteger powNumber, BigInteger root, BigInteger mod
) implements WsPayload {
}
