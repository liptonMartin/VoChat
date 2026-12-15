package com.lipton.vochat_client.clients;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.bodies.*;
import com.lipton.vochat_client.crypto.models.Algorithm;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;
import com.lipton.vochat_client.dto.*;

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
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<Void> logoutAsync(String token) {
        var request = createPostAuthRequest(token, url + "/auth/logout", HttpRequest.BodyPublishers.noBody());
        return sendRequest(request).thenAccept(_ -> {});
    }

    public CompletableFuture<LoginResponseDto> loginAsync(
            String username, String password
    ) throws JsonProcessingException {
        var url = this.url + "/auth/login";

        var rawBody = new LoginBody(username, password);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostRequest(url, body);
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<RoomDto> createRoomAsync(
            String jwtToken, UUID partnerId, BigInteger powNumber, BigInteger root, BigInteger mod,
            Algorithm algorithm, EncryptMode encryptMode, PaddingMode paddingMode
    ) throws JsonProcessingException {
        var url = this.url + "/chat/create";

        var rawBody = new CreateRoomBody(partnerId, powNumber, root, mod, algorithm, encryptMode, paddingMode);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostAuthRequest(jwtToken, url, body);
        return genericRequest(request, new TypeReference<>() {});
    }


    public CompletableFuture<RoomDto> acceptRoomAsync(
            String jwtToken, UUID roomId, UUID creatorId, BigInteger powNumber, BigInteger root, BigInteger mod
    ) throws JsonProcessingException {
        var url = this.url + "/chat/accept";

        var rawBody = new AcceptRoomBody(roomId, creatorId, powNumber, root, mod);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostAuthRequest(jwtToken, url, body);
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<Void> sendTextMessage(
            String jwtToken, UUID roomId, byte[] message, long createdAt, byte[] accumulationHash,
            byte[] initializationVector
    ) throws JsonProcessingException {
        var url = this.url + "/chat/send?roomId=" + roomId.toString();

        var rawBody = new SendMessageBody(message, createdAt, accumulationHash, initializationVector);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostAuthRequest(jwtToken, url, body);
        return sendRequest(request).thenAccept(_ -> {});
    }

    public CompletableFuture<Void> sendFileMessage(
            String jwtToken,
            UUID roomId,
            byte[] message,
            String filename,
            long createdAt,
            byte[] accumulationHash,
            long currentChunk,
            long chunkCount,
            byte[] initializationVector
    ) throws JsonProcessingException {
        var url = this.url + "/chat/send?roomId=" + roomId.toString();

        var rawBody = new SendMessageBody(
                message, filename, createdAt, accumulationHash, true, currentChunk, chunkCount, initializationVector
        );
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = createPostAuthRequest(jwtToken, url, body);
        return sendRequest(request).thenAccept(_ -> {});
    }

    public CompletableFuture<Void> cancelFileSendingAsync(
            String jwtToken, UUID roomId, byte[] accumulationHash
    ) {
        try {
            var url = this.url + "/chat/send/cancel?roomId=" + roomId.toString();
            var rawBody = new CancelSendingFileBody(accumulationHash);
            var json = objectMapper.writeValueAsString(rawBody);
            var body = HttpRequest.BodyPublishers.ofString(json);
            var request = createPostAuthRequest(jwtToken, url, body);
            return sendRequest(request).thenAccept(_ -> {});
        } catch (JsonProcessingException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    public CompletableFuture<List<UserDto>> getUsersAsync(String jwtToken) {
        var url = this.url + "/users";
        var request = createGetAuthRequest(url, jwtToken);
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<List<ContactDto>> getContactsAsync(String jwtToken) {
        var request = createGetAuthRequest(url + "/contact/list", jwtToken);
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<Void> inviteContactAsync(String jwtToken, UUID inviteeId) {
        return postContactAsync(jwtToken, "/invite", new InviteContactBody(inviteeId));
    }

    public CompletableFuture<Void> acceptContactAsync(String jwtToken, UUID inviterId) {
        return postContactAsync(jwtToken, "/invite/accept", new ProcessInvitationBody(inviterId));
    }

    public CompletableFuture<Void> declineContactAsync(String jwtToken, UUID inviterId) {
        return postContactAsync(jwtToken, "/invite/decline", new ProcessInvitationBody(inviterId));
    }

    public CompletableFuture<Void> deleteContactAsync(String jwtToken, UUID userId) {
        return postContactAsync(jwtToken, "/delete", new DeleteContactBody(userId));
    }

    public CompletableFuture<Void> deleteRoomAsync(String jwtToken, UUID roomId) {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(url + "/chat?roomId=" + roomId))
                .header("Authorization", "Bearer " + jwtToken)
                .timeout(defaultTimeout)
                .DELETE()
                .build();
        return sendRequest(request).thenAccept(_ -> {});
    }

    public CompletableFuture<RoomDto> getRoomAsync(String jwtToken, UUID roomId) {
        var url = this.url + "/chat?roomId=" + roomId;
        var request = createGetAuthRequest(url, jwtToken);
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<List<RoomDto>> fetchAcceptedRooms(String jwtToken) {
        var url = this.url + "/chat/fetch/accepted";
        var request = createGetAuthRequest(url, jwtToken);
        return genericRequest(request, new TypeReference<>() {});
    }

    public CompletableFuture<List<RoomDto>> fetchNewRooms(String jwtToken) {
        var url = this.url + "/chat/fetch/new";
        var request = createGetAuthRequest(url, jwtToken);
        return genericRequest(request, new TypeReference<>() {});
    }

    private CompletableFuture<Void> postContactAsync(String jwtToken, String path, Object body) {
        try {
            var json = HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body));
            var request = createPostAuthRequest(jwtToken, url + "/contact" + path, json);
            return sendRequest(request).thenAccept(_ -> {});
        } catch (JsonProcessingException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private <T> CompletableFuture<T> genericRequest(HttpRequest request, TypeReference<T> type) {
        return sendRequest(request).thenApply(body -> {
            try {
                return objectMapper.readValue(body, type);
            } catch (JsonProcessingException e) {
                throw new CompletionException(e);
            }
        });
    }

    private CompletableFuture<String> sendRequest(HttpRequest request) {
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("Http error: " + response.statusCode());
            }
            return response.body();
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
