package com.lipton.vochat_client.dto;

import java.util.UUID;

public record CreateRoomDto(UUID partnerId, String partnerName) {
}
