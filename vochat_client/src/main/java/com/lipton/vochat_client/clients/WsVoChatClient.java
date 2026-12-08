package com.lipton.vochat_client.clients;

import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

@Slf4j
public class WsVoChatClient {
    private final HttpClient client = HttpClient.newBuilder().build();

    private volatile WebSocket webSocket;

    private final String url = "ws://localhost:8080/ws";

    public void connect(String token, Consumer<String> onMessage) {
        client.newWebSocketBuilder()
                .header("Authorization", "Bearer " + token)
                .buildAsync(URI.create(url), new WebSocket.Listener() {
                    private final StringBuilder buffer = new StringBuilder();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        log.info("Successfully connect to web socket");
                        WebSocket.Listener.super.onOpen(webSocket);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        buffer.append(data);
                        if (last) {
                            var message = buffer.toString();
                            buffer.setLength(0);

                            log.info("Handle message: {}", message);
                            onMessage.accept(message);
                        }

                        webSocket.request(1);
                        log.info("Waiting next message");
                        return null;
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        if (statusCode == 0)
                            log.info("Web socket session was closed by reasonCode {} and reason {}", statusCode, reason);
                        else
                            log.error("Web socket session was closed by reasonCode {} and reason {}", statusCode, reason);
                        WsVoChatClient.this.webSocket = null;
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        log.error("Web socket error {}", error.getMessage());
                        WsVoChatClient.this.webSocket = null;
                        webSocket.sendClose(1001, "Error while web socket connection");
                    }
                })
                .thenAccept(ws -> this.webSocket = ws)
                .exceptionally(error -> {
                    log.error("Connection to web socket failed: {}", error.getMessage());
                    webSocket = null;
                    return null;
                });
    }

    public void disconnect() {
        WebSocket ws = this.webSocket;

        if (ws == null) {
            log.warn("Failed to disconnect, because ws not started");
            return;
        }
        ws.sendClose(WebSocket.NORMAL_CLOSURE, "Client disconnected")
                .thenAccept(_ -> {
                    this.webSocket = null;
                    log.info("Close frame sent");
                })
                .exceptionally(error -> {
                    log.error("Failed to close WebSocket", error);
                    ws.abort();
                    return null;
                });
    }

    public void send(String message) {
        if (webSocket == null) {
            log.error("The web socket is null!");
            throw new IllegalStateException("WebSocket not connected");
        }

        webSocket.sendText(message, true);
    }
}
