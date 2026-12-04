package com.lipton.ws.app;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.HashMap;
import java.util.UUID;

@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class SessionRegistry {

    private final HashMap<UUID, WebSocketSession> sessions = new HashMap<>();

    public WebSocketSession get(UUID id) {
        return sessions.get(id);
    }

    public void add(UUID id, WebSocketSession session) {
        sessions.put(id, session);
    }

    public void removeAndCloseSession(UUID id, CloseStatus status) {
        var session = sessions.remove(id);
        if (session == null) {
            log.warn("Trying to remove not existed session from registry: key {}", id);
            return;
        }

        try {
            if (session.isOpen())
                session.close(status);

            log.info("Successfully remove session, key {}", id);
        } catch (IOException e) {
            log.error("Error while removing session from registries: {}, key {}", e.getMessage(), id);
        }
    }

    public boolean isExist(UUID id) {
        return sessions.containsKey(id);
    }
}
