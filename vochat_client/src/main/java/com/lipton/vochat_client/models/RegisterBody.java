package com.lipton.vochat_client.models;

public record RegisterBody(String username, String name, String surname, String password, String confirmPassword) {
}
