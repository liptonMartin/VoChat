package com.lipton.chat.models;

import jakarta.validation.constraints.NotNull;

public record SendMessageBody(@NotNull byte[] message, long createdAt) {
}
