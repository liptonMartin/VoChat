package com.lipton.ws.app;

import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.UUID;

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

    public boolean remove(UUID id, WebSocketSession session) {
        return sessions.remove(id, session);
    }

    public boolean isExist(UUID id) {
        var session = sessions.get(id);
        return session != null && session.isOpen();
    }
}
