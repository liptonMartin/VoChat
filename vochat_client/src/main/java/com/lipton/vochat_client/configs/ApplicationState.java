package com.lipton.vochat_client.configs;

public class ApplicationState {
    private String jwtToken;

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
}
