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
    private volatile long connectionGeneration;

    private final String url = "ws://localhost:8080/ws";

    public synchronized void connect(String token, Consumer<String> onMessage) {
        long generation = ++connectionGeneration;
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

                            if (generation == connectionGeneration) {
                                log.info("Handle message: {}", message);
                                onMessage.accept(message);
                            }
                        }

                        webSocket.request(1);
                        log.info("Waiting next message");
                        return null;
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        if (statusCode == WebSocket.NORMAL_CLOSURE)
                            log.info("Web socket session was closed by reasonCode {} and reason {}", statusCode, reason);
                        else
                            log.error("Web socket session was closed by reasonCode {} and reason {}", statusCode, reason);
                        clearSocket(webSocket);
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        log.error("Web socket error {}", error.getMessage());
                        clearSocket(webSocket);
                        webSocket.sendClose(1001, "Error while web socket connection");
                    }
                })
                .thenAccept(ws -> registerSocket(generation, ws))
                .exceptionally(error -> {
                    log.error("Connection to web socket failed: {}", error.getMessage());
                    return null;
                });
    }

    private synchronized void registerSocket(long generation, WebSocket socket) {
        if (generation != connectionGeneration) {
            closeSocket(socket);
        } else if (!socket.isOutputClosed() && !socket.isInputClosed()) {
            webSocket = socket;
        }
    }

    private synchronized void clearSocket(WebSocket socket) {
        if (webSocket == socket) {
            webSocket = null;
        }
    }

    public synchronized void disconnect() {
        connectionGeneration++;
        WebSocket ws = this.webSocket;
        this.webSocket = null;

        if (ws != null) {
            closeSocket(ws);
        }
    }

    private void closeSocket(WebSocket ws) {
        ws.sendClose(WebSocket.NORMAL_CLOSURE, "Client disconnected")
                .thenAccept(_ -> log.info("Close frame sent"))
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
