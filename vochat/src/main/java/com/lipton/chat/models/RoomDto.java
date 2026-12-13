package com.lipton.chat.models;

import java.math.BigInteger;
import java.util.UUID;

public record RoomDto(
        UUID roomId,
        UUID creatorId,
        UUID partnerId,
        BigInteger powNumber,
        BigInteger powPartnerNumber,
        BigInteger root,
        BigInteger mod,
        Algorithm algorithm,
        EncryptMode encryptMode,
        PaddingMode paddingMode,
        boolean isOnlineCreator,
        boolean isOnlinePartner
) {
}
