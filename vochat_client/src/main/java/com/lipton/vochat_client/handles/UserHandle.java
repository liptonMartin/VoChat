package com.lipton.vochat_client.handles;

import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.dto.UserDto;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class UserHandle {
    private final VoChatClient client;

    public UserHandle(VoChatClient client) {
        this.client = client;
    }

    public CompletableFuture<List<UserDto>> getUsers(String jwtToken) {
        return client.getUsersAsync(jwtToken);
    }
}
