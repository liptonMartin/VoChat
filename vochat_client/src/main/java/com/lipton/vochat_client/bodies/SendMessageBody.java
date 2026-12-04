package com.lipton.vochat_client.bodies;

public record SendMessageBody(byte[] message, long createdAt) {
}
