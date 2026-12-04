package com.lipton.vochat_client.bodies;

import java.math.BigInteger;
import java.util.UUID;

public record AcceptRoomBody(
        UUID roomId,
        UUID creatorId,
        BigInteger powNumber,
        BigInteger root,
        BigInteger mod
) {
}