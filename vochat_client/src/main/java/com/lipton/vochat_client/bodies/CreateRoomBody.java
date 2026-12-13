package com.lipton.vochat_client.bodies;

import com.lipton.vochat_client.crypto.models.Algorithm;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;

import java.math.BigInteger;
import java.util.UUID;

public record CreateRoomBody(
        UUID partnerId,
        BigInteger powNumber,
        BigInteger root,
        BigInteger mod,
        Algorithm algorithm,
        EncryptMode encryptMode,
        PaddingMode paddingMode
) {
}
