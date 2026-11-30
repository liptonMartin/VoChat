package com.lipton.chat.models;

import jakarta.validation.constraints.NotNull;

import java.math.BigInteger;
import java.util.UUID;

public record AcceptRoomBody(
        @NotNull UUID roomId,
        @NotNull UUID creatorId,
        @NotNull BigInteger powNumber,
        @NotNull BigInteger root,
        @NotNull BigInteger mod
) {
}
