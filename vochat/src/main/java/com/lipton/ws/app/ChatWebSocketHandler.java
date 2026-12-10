package com.lipton.ws.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.ws.models.WsMessage;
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
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final Clock clock;
    private final SessionRegistry registry;
    private final ObjectMapper mapper;

    public boolean isUserOnline(UUID userId) {
        return registry.isExist(userId);
    }

    public boolean isAllOnline(UUID[] userIds) {
        for (var userId : userIds)
            if (!registry.isExist(userId))
                return false;

        return true;
    }

    public void sendMessage(@NonNull UUID userId, @NonNull WsMessage wsMessage) throws IOException {
        var session = registry.get(userId);
        if (session == null || !session.isOpen()) {
            log.warn("[user: {}] Failed to send message to web socket, because user doesn't have active session", userId);
            return;
        }

        var token = getToken(session.getPrincipal());
        if (isExpiredToken(token, session.getId())) {
            registry.removeAndCloseSession(userId, CloseStatus.POLICY_VIOLATION);
            log.warn("[user: {}] Failed to send message to web socket, because user has expired token, the user will remove from registry", userId);
            return;
        }

        var message = mapper.writeValueAsString(wsMessage);
        session.sendMessage(new TextMessage(message));
        log.info("[user: {}] Successfully sent message {} to user", userId, wsMessage);
    }

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) throws Exception {
        var principal = session.getPrincipal();
        if (principal == null) {
            log.error("[{}] Failed to connect, authentication not provided. Session will be closed", session.getId());
            safeCloseSession(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        var userId = getUserId(principal, session.getId());
        if (userId == null) {
            log.error("[{}] Invalid jwt authentication. Session will be closed", session.getId());
            safeCloseSession(session, CloseStatus.POLICY_VIOLATION);
            return;
        }

        // TODO: дернуть ContactHandler , чтобы он отправим всем контактам оповещение, что пользователь онлайн
        registry.add(userId, session);

        log.info("[{}] Connected user {}", session.getId(), principal.getName());
        session.sendMessage(new TextMessage("connection established"));
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
        log.warn("[{}] Unexpected received message from client {}", session.getId(), message);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, @NonNull CloseStatus status) {
        var principal = session.getPrincipal();
        var userId = getUserId(principal, session.getId());
        // TODO: дернуть ContactHandler , чтобы он отправим всем контактам оповещение, что пользователь оффлайн
        registry.removeAndCloseSession(userId, status);
        log.info("[{}] Closed session, status: {}", session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        log.error("[{}] Websocket transport error: {}", session.getId(), exception.getMessage());
        var principal = session.getPrincipal();
        var userId = getUserId(principal, session.getId());
        // TODO: дернуть ContactHandler , чтобы он отправим всем контактам оповещение, что пользователь оффлайн
        registry.removeAndCloseSession(userId, CloseStatus.NO_CLOSE_FRAME);
        log.info("[{}] The session was closed by handle transport error", session.getId());

    }

    private UUID getUserId(Principal principal, String sessionId) {
        if (principal == null) {
            log.error("[{}] Failed to connect, invalid authentication provided. Session will be closed", sessionId);
            return null;
        }

        var token = getToken(principal);
        if (token == null) {
            log.error("[{}] Failed to connect, not jwt token provided. Session will be closed", sessionId);
            return null;
        }

        var userIdString = token.getSubject();
        if (userIdString == null) {
            log.error("[{}] Failed to connect, not subject in jwt token. Session will be closed", sessionId);
            return null;
        }

        return UUID.fromString(userIdString);
    }

    private boolean isExpiredToken(OAuth2Token token, String sessionId) {
        if (token == null) {
            log.error("[{}] Check token failed, jwt token not provided", sessionId);
            return true;
        }

        if (isExpiredToken(token)) {
            log.error("[{}] Check token failed, jwt token was expired", sessionId);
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
