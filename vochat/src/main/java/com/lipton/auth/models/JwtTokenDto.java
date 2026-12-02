package com.lipton.auth.models;

import java.util.UUID;

public record JwtTokenDto(UUID userId, String token) {
}
