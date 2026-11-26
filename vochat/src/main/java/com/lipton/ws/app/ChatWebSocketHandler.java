package com.lipton.ws.app;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.security.Principal;
import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final Clock clock;

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) throws Exception {
        var principal = session.getPrincipal();

        if (principal == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        log.info("[{}] Connected user {}", session.getId(), principal.getName());
        session.sendMessage(new TextMessage("connection established"));
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) throws IOException {
        var principal = session.getPrincipal();
        if (isExpiredToken(principal)) {
            log.error("[{}] Check token failed", session.getId());
            if (session.isOpen()) {
                session.close(CloseStatus.POLICY_VIOLATION);
                log.info("[{}] The session was closed by check jwt token", session.getId());
            }
        }

        log.info("[{}] Received message {}", session.getId(), message);
        session.sendMessage(new TextMessage(message.toString()));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, @NonNull CloseStatus status) {
        log.info("[{}] Closed session, status: {}", session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        log.error("[{}] Websocket transport error: {}", session.getId(), exception.getMessage());

        if (session.isOpen())
            session.close(CloseStatus.SERVER_ERROR);
        log.info("[{}] The session was closed by handle transport error", session.getId());

    }

    private boolean isExpiredToken(Principal principal) {
        if (principal instanceof JwtAuthenticationToken token) {
            var expiredAt = token.getToken().getExpiresAt();
            var instance = clock.instant();
            return expiredAt != null && !instance.isBefore(expiredAt);
        }

        return false;

    }
}
