package com.lipton.vochat_client.models;

public record RegisterResponseDto(String userId, String username, String name, String surname) {
    public String toString() {
        return String.format("Пользователь (%s): username: %s, name: %s, surname: %s", userId, username, name, surname);
    }

}
