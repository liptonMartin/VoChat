package com.lipton.chat.models;

import java.math.BigInteger;
import java.util.UUID;

public record CreateRoomBody(UUID partnerId, BigInteger powNumber, BigInteger root, BigInteger mod) {
}
