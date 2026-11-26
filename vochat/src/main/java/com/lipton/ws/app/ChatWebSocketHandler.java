package com.lipton.ws.app;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.security.Principal;
import java.time.Clock;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final Clock clock;
    private final SessionRegistry registry;

    public void sendMessage(@NonNull UUID userId, @NonNull String message) throws IOException {
        var session = registry.get(userId);
        if (session == null || !session.isOpen()) {
            log.warn("Failed to send message to web socket, because user doesn't have active session");
            return;
        }

        if (checkExpiredToken(session)) {
            return;
        }

        session.sendMessage(new TextMessage(message));
    }

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) throws Exception {
        var principal = session.getPrincipal();

        if (principal == null) {
            log.error("[{}] Failed to connect, invalid authentication provided. Session will be closed", session.getId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        var token = getToken(principal);
        if (token == null) {
            log.error("[{}] Failed to connect, not jwt token provided. Session will be closed", session.getId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        var userIdString = token.getSubject();
        if (userIdString == null) {
            log.error("[{}] Failed to connect, not subject in jwt token. Session will be closed", session.getId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        var userId = UUID.fromString(userIdString);
        registry.add(userId, session);

        log.info("[{}] Connected user {}", session.getId(), principal.getName());
        session.sendMessage(new TextMessage("connection established"));
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) throws IOException {
        if (checkExpiredToken(session))
            return;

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

    private boolean checkExpiredToken(WebSocketSession session) throws IOException {
        var token = getToken(session.getPrincipal());
        if (token == null) {
            log.error("[{}] Check token failed, jwt token not provided", session.getId());
            safeCloseSession(session, CloseStatus.POLICY_VIOLATION);
            return true;
        }

        if (isExpiredToken(token)) {
            log.error("[{}] Check token failed, jwt token was expired", session.getId());
            safeCloseSession(session, CloseStatus.POLICY_VIOLATION);
            return true;
        }
        return false;
    }

    private boolean isExpiredToken(OAuth2Token token) {
        var expiredAt = token.getExpiresAt();
        var instance = clock.instant();
        return expiredAt != null && !instance.isBefore(expiredAt);
    }

    private Jwt getToken(Principal principal) {
        if (principal instanceof JwtAuthenticationToken token)
            return token.getToken();
        return null;
    }

    private void safeCloseSession(WebSocketSession session, CloseStatus status) throws IOException {
        if (session.isOpen()) {
            var sessionId = session.getId();
            log.info("[{}] The session will be closed...", sessionId);
            session.close(status);
            log.info("[{}] The session successfully closed", sessionId);
        }
    }
}
