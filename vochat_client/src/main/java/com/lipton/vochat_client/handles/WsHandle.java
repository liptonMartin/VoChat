package com.lipton.vochat_client.handles;

import com.lipton.vochat_client.clients.WsVoChatClient;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.function.Consumer;

@Slf4j
public class WsHandle {
    private final WsVoChatClient client;
    private final HashMap<String, Consumer<String>> subscribers = new HashMap<>();

    public WsHandle(WsVoChatClient client) {
        this.client = client;
    }

    public void subscribe(String key, Consumer<String> onMessage) {
        log.info("subscribe key {}", key);
        subscribers.put(key, onMessage);
    }

    public void unsubscribe(String key) {
        log.info("unsubscribe key {}", key);
        subscribers.remove(key);
    }

    public void start(String token) {
        client.connect(token, message -> {
            subscribers.forEach((key, onMessage) -> {
                log.info("Starting process message for subscriber {}", key);
                onMessage.accept(message);
            });
        });
    }
}
