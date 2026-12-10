package com.lipton.vochat_client.configs;

import java.util.UUID;

public class ApplicationState {
    private String jwtToken;
    private UUID userId;
    private String username;

    public ApplicationState() {
    }

    public boolean isAuthenticated() {
        return jwtToken != null && !jwtToken.isBlank();
    }

    public String getJwtToken() {
        return jwtToken;
    }

    public void setJwtToken(String jwtToken) {
        this.jwtToken = jwtToken;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void clear() {
        jwtToken = null;
        userId = null;
        username = null;
    }
}
