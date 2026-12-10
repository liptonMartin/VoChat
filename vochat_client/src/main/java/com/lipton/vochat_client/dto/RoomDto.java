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
        BigInteger mod,
        boolean isOnlineCreator,
        boolean isOnlinePartner
) {
    public UUID peerId(UUID userId) {
        return creatorId.equals(userId) ? partnerId : creatorId;
    }

    public boolean peerOnline(UUID userId) {
        return creatorId.equals(userId) ? isOnlinePartner : isOnlineCreator;
    }
}
