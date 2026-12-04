package com.lipton.vochat_client.clients;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.bodies.AcceptRoomBody;
import com.lipton.vochat_client.bodies.CreateRoomBody;
import com.lipton.vochat_client.bodies.LoginBody;
import com.lipton.vochat_client.dto.*;
import com.lipton.vochat_client.bodies.RegisterBody;

import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public class VoChatClient {
    private final HttpClient client;

    private final String url = "http://localhost:8080/api";
    private final Duration defaultTimeout = Duration.ofSeconds(5);

    private final ObjectMapper objectMapper = new ObjectMapper();

    public VoChatClient() {
        this.client = HttpClient.newBuilder().connectTimeout(defaultTimeout).build();
    }

    public CompletableFuture<RegisterResponseDto> registerAsync(
            String username, String name, String surname, String password, String confirmPassword
    ) throws JsonProcessingException {
        var url = this.url + "/auth/register";

        var rawBody = new RegisterBody(username, name, surname, password, confirmPassword);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostRequest(url, body);

        return client
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300)
                        throw new RuntimeException("Http error: " + response.statusCode());

                    try {
                        return objectMapper.readValue(response.body(), RegisterResponseDto.class);
                    } catch (JsonProcessingException e) {
                        throw new CompletionException(e);
                    }
                });
    }

    public CompletableFuture<LoginResponseDto> loginAsync(
            String username, String password
    ) throws JsonProcessingException {
        var url = this.url + "/auth/login";

        var rawBody = new LoginBody(username, password);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostRequest(url, body);

        return client
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300)
                        throw new RuntimeException("Http error: " + response.statusCode());

                    try {
                        return objectMapper.readValue(response.body(), LoginResponseDto.class);
                    } catch (JsonProcessingException e) {
                        throw new CompletionException(e);
                    }
                });
    }

    public CompletableFuture<CreateRoomDto> createRoomAsync(
            String jwtToken, UUID partnerId, BigInteger powNumber, BigInteger root, BigInteger mod
    ) throws JsonProcessingException {
        var url = this.url + "/chat/create";

        var rawBody = new CreateRoomBody(partnerId, powNumber, root, mod);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostAuthRequest(jwtToken, url, body);

        return client
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300)
                        throw new RuntimeException("Http error: " + response.statusCode());

                    try {
                        return objectMapper.readValue(response.body(), CreateRoomDto.class);
                    } catch (JsonProcessingException e) {
                        throw new CompletionException(e);
                    }
                });
    }


    public CompletableFuture<RoomDto> acceptRoomAsync(
            String jwtToken, UUID roomId, UUID creatorId, BigInteger powNumber, BigInteger root, BigInteger mod
    ) throws JsonProcessingException {
        var url = this.url + "/chat/accept";

        var rawBody = new AcceptRoomBody(roomId, creatorId, powNumber, root, mod);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostAuthRequest(jwtToken, url, body);

        return client
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300)
                        throw new RuntimeException("Http error: " + response.statusCode());

                    try {
                        return objectMapper.readValue(response.body(), RoomDto.class);
                    } catch (JsonProcessingException e) {
                        throw new CompletionException(e);
                    }
                });
    }

    public CompletableFuture<List<UserDto>> getUsersAsync(
            String jwtToken
    ) {
        var url = this.url + "/users";

        var request = createGetAuthRequest(url, jwtToken);

        return client
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300)
                        throw new RuntimeException("Http error: " + response.statusCode());

                    try {
                        return objectMapper.readValue(response.body(), new TypeReference<>() {
                        });
                    } catch (JsonProcessingException e) {
                        throw new CompletionException(e);
                    }
                });
    }

    public CompletableFuture<RoomDto> getRoomAsync(String jwtToken, UUID roomId) {
        var url = this.url + "/chat?roomId=" + roomId;

        var request = createGetAuthRequest(url, jwtToken);

        return client
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300)
                        throw new RuntimeException("Http error: " + response.statusCode());

                    try {
                        return objectMapper.readValue(response.body(), new TypeReference<>() {
                        });
                    } catch (JsonProcessingException e) {
                        throw new CompletionException(e);
                    }
                });
    }

    private HttpRequest createPostRequest(String url, HttpRequest.BodyPublisher body) {
        return HttpRequest
                .newBuilder()
                .uri(URI.create(url))
                .timeout(defaultTimeout)
                .POST(body)
                .header("Content-Type", "application/json")
                .build();
    }

    private HttpRequest createPostAuthRequest(String jwtToken, String url, HttpRequest.BodyPublisher body) {
        return HttpRequest
                .newBuilder()
                .uri(URI.create(url))
                .header("Authorization", "Bearer " + jwtToken)
                .timeout(defaultTimeout)
                .POST(body)
                .header("Content-Type", "application/json")
                .build();
    }

    private HttpRequest createGetAuthRequest(String url, String jwtToken) {
        return HttpRequest
                .newBuilder()
                .uri(URI.create(url))
                .header("Authorization", "Bearer " + jwtToken)
                .timeout(defaultTimeout)
                .GET()
                .header("Content-Type", "application/json")
                .build();
    }
}
