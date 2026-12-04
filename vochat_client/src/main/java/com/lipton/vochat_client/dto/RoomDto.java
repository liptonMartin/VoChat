package com.lipton.vochat_client.dto;

import java.math.BigInteger;
import java.util.UUID;

public record RoomDto(
        UUID roomId,
        UUID creatorId,
        UUID partnerId,
        BigInteger powNumber,
        BigInteger powPartnerNumber,
        BigInteger root,
        BigInteger mod
) {
}