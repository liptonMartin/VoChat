package com.lipton.vochat_client.dto;

import java.util.UUID;

public record LoginResponseDto(UUID userId, String token) {
}
