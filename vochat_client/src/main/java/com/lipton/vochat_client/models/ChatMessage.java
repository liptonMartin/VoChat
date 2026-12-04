package com.lipton.vochat_client.models;

public record ChatMessage(String message, String senderUsername, long createdAt) {
    @Override
    public String toString() {
        return createdAt() + ":" + senderUsername() + ":" + message();
    }

}
