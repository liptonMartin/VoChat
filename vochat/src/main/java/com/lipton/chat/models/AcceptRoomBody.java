package com.lipton.chat.models;

import java.math.BigInteger;
import java.util.UUID;

public record AcceptRoomBody(UUID roomId, UUID creatorId, BigInteger powNumber, BigInteger root, BigInteger mod) {
}
