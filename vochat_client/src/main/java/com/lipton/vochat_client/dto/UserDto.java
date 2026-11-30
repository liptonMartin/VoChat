package com.lipton.vochat_client.dto;

import java.util.UUID;

public record UserDto(UUID userId, String username, String name, String surname) {
}
