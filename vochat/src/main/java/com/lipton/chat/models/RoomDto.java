package com.lipton.chat.models;

import java.math.BigInteger;
import java.util.UUID;

public record RoomDto(
        UUID roomId, UUID creatorId, UUID partnerId, BigInteger powNumber, BigInteger root, BigInteger mod) {
}
