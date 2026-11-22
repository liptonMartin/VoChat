package com.lipton.vochat_client.clients;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.models.RegisterBody;
import com.lipton.vochat_client.models.RegisterResponseDto;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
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

    public CompletableFuture<RegisterResponseDto> RegisterAsync(
            String username, String name, String surname, String password, String confirmPassword
    ) throws JsonProcessingException {
        var url = this.url + "/auth/register";

        var rawBody = new RegisterBody(username, name, surname, password, confirmPassword);
        var json = objectMapper.writeValueAsString(rawBody);
        var body = HttpRequest.BodyPublishers.ofString(json);

        var request = HttpRequest
                .newBuilder()
                .uri(URI.create(url))
                .timeout(defaultTimeout)
                .POST(body)
                .header("Content-Type", "application/json")
                .build();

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
}
