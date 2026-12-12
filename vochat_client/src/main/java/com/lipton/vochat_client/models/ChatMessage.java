package com.lipton.vochat_client.models;

import lombok.NonNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record ChatMessage(String message, String senderUsername, long createdAt, boolean isFile) {
    @Override
    public @NonNull String toString() {
        String date = Instant.ofEpochMilli(createdAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));

        return String.format("[%s] %s: %s", date, senderUsername, message);
    }

}
