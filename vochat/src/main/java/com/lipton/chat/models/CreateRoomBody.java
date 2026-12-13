package com.lipton.chat.models;

import jakarta.validation.constraints.NotNull;

import java.math.BigInteger;
import java.util.UUID;

public record CreateRoomBody(
        @NotNull UUID partnerId,
        @NotNull BigInteger powNumber,
        @NotNull BigInteger root,
        @NotNull BigInteger mod,
        @NotNull Algorithm algorithm,
        @NotNull EncryptMode encryptMode,
        @NotNull PaddingMode paddingMode
) {
}
