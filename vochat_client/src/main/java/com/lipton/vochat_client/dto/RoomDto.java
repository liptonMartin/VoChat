package com.lipton.vochat_client.dto;

import com.lipton.vochat_client.crypto.models.Algorithm;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;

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
    public UUID peerId(UUID userId) {
        return creatorId.equals(userId) ? partnerId : creatorId;
    }

    public boolean peerOnline(UUID userId) {
        return creatorId.equals(userId) ? isOnlinePartner : isOnlineCreator;
    }
}
