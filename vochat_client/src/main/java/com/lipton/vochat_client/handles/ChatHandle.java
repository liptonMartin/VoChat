package com.lipton.vochat_client.handles;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.context.CryptoContext;
import com.lipton.vochat_client.crypto.diffiehellman.PrimitiveRootOfUnityGenerator;
import com.lipton.vochat_client.dto.ChatMessageDto;
import com.lipton.vochat_client.dto.RoomDto;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
import com.lipton.vochat_client.models.ChatMessage;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Slf4j
public class ChatHandle {
    private final VoChatClient client;
    private final Connection connection;

    private final Random random = new Random();
    private final int numBits = 512;

    public ChatHandle(VoChatClient client, Connection connection) {
        this.client = client;
        this.connection = connection;
    }

    public void createRoom(String jwtToken, UUID partnerId) throws JsonProcessingException {
        var mod = BigInteger.probablePrime(numBits, random);
        var number = new BigInteger(numBits, random);
        var root = PrimitiveRootOfUnityGenerator.generateFirst(mod, true);

        var powNumber = root.modPow(number, mod);

        client
                .createRoomAsync(jwtToken, partnerId, powNumber, root, mod)
                .whenComplete((response, error) -> {
                    try {
                        saveRoomLocal(response.roomId(), number.toString());
                    } catch (SQLException e) {
                        // TODO: remove room from server
                        log.error("Failed to save created room to local database");
                    }
                });
    }

    public CompletableFuture<Void> processOpenChat(UUID userId, RoomDto roomDto, String jwtToken) {
        var creatorId = roomDto.creatorId();

        try {
            if (Objects.equals(userId, creatorId)) {
                processOpenChatCreator(roomDto);
                return CompletableFuture.completedFuture(null);
            }

            return processOpenChatPartner(roomDto, jwtToken);
        } catch (PartnerNotAcceptRoom | SQLException | JsonProcessingException e) {
            throw new CompletionException(e);
        }
    }

    private void processOpenChatCreator(RoomDto roomDto) throws PartnerNotAcceptRoom, SQLException {
        if (roomDto.powPartnerNumber() == null) {
            log.info("The partner have not accepted the room yet");
            throw new PartnerNotAcceptRoom();
        }

        var sql = "SELECT key, number FROM keys WHERE room_id = ?";
        String number;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomDto.roomId());

            var result = statement.executeQuery();
            if (!result.next()) {
                log.error("The system version is inconsistent");
                throw new OperationNotSupportedException("The room not in SQLite local base");
            }

            var key = result.getString("key");
            if (key != null)
                return;

            number = result.getString("number");
        } catch (OperationNotSupportedException e) {
            throw new CompletionException(e);
        }

        var bigIntegerNumber = new BigInteger(number);
        var keyData = bigIntegerNumber.modPow(roomDto.powPartnerNumber(), roomDto.mod()).toString();
        byte[] key;
        try {
            key = MessageDigest.getInstance("MD5").digest(keyData.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            log.error("Internal client error: no algo MD5 for hash key");
            throw new RuntimeException(e);
        }

        saveKeyLocal(roomDto.roomId(), key);
    }

    private CompletableFuture<Void> processOpenChatPartner(
            RoomDto roomDto, String jwtToken
    ) throws JsonProcessingException {
        var roomId = roomDto.roomId();

        var number = new BigInteger(numBits, random);

        var root = roomDto.root();
        var mod = roomDto.mod();
        var powNumberPartner = root.modPow(number, mod);

        if (!safeIsExistRoom(roomId))
            safeCreateRoomForPartnerLocal(roomId, number.toString());

        return client
                .acceptRoomAsync(jwtToken, roomId, roomDto.creatorId(), powNumberPartner, root, mod)
                .thenAcceptAsync(_ -> {
                    var powNumber = roomDto.powNumber();
                    var keyData = powNumber.modPow(number, mod).toString();
                    try {
                        var key = MessageDigest.getInstance("MD5").digest(keyData.getBytes(StandardCharsets.UTF_8));
                        saveKeyLocal(roomId, key);
                    } catch (SQLException e) {
                        throw new CompletionException(e);
                    } catch (NoSuchAlgorithmException e) {
                        log.error("Internal client error: failed to save key, invalid algo MG5");
                        throw new CompletionException(e);
                    }
                });
    }

    public CompletableFuture<List<ChatMessage>> loadChat(UUID roomId) {
        var getMessagesSql = "SELECT message, sender_username, created_at FROM messages WHERE room_id = ? LIMIT 50";
        var getKeySql = "SELECT key FROM keys WHERE room_id = ?";

        try (
                var statementMessage = connection.prepareStatement(getMessagesSql);
                var statementKey = connection.prepareStatement(getKeySql)
        ) {
            statementMessage.setObject(1, roomId);
            statementKey.setObject(1, roomId);

            var messagesResult = statementMessage.executeQuery();
            var keyResult = statementKey.executeQuery();

            if (!keyResult.next()) {
                log.error("The system version is inconsistent (key does not exist)");
                throw new OperationNotSupportedException("The room not in SQLite local base");
            }

            var messages = new ArrayList<ChatMessage>();

            while (messagesResult.next()) {
                var message = messagesResult.getString("message");
                var senderUsername = messagesResult.getString("sender_username");
                var createdAt = messagesResult.getLong("created_at");

                var chatMessage = new ChatMessage(message, senderUsername, createdAt);
                messages.add(chatMessage);
            }

            return CompletableFuture.completedFuture(messages);
        } catch (SQLException | OperationNotSupportedException e) {
            throw new CompletionException(e);
        }
    }

    public CompletableFuture<byte[]> encryptMessageAsync(CryptoContext context, String message) {
        var bytes = message.getBytes(StandardCharsets.UTF_8);
        return context.encryptAsync(bytes);
    }

    public CompletableFuture<ChatMessageDto> sendMessage(String token, byte[] encrypted, UUID roomId) {
        var createdAt = Instant.now().toEpochMilli();

        try {
            return client.sendMessage(token, roomId, encrypted, createdAt);
        } catch (JsonProcessingException e) {
            log.error("Failed send message, error: {}", e.getMessage());
            throw new CompletionException(e);
        }
    }

    public void saveDecryptedMessageLocal(
            UUID roomId, String decryptedMessage, String senderUsername, Long createdAt
    ) {
        var sql = """
                INSERT INTO messages
                (room_id, message, sender_username, created_at)
                VALUES (?, ?, ?, ?)
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, decryptedMessage);
            statement.setString(3, senderUsername);
            statement.setLong(4, createdAt);

            statement.execute();
        } catch (SQLException e) {
            log.error("Failed to save message local, error: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    public String processPartnerAcceptRoom(
            UUID roomId, BigInteger powPartnerPow, BigInteger mod
    ) throws SQLException, OperationNotSupportedException {
        var sql = "SELECT number FROM keys WHERE room_id = ?";

        String numberString;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);

            var result = statement.executeQuery();
            if (!result.next()) {
                log.error("The system version is inconsistent: partner accept room, but creator don't save to local db");
                throw new OperationNotSupportedException("The room not in SQLite local base");
            }

            numberString = result.getString("number");
        }

        var number = new BigInteger(numberString);
        var keyData = powPartnerPow.modPow(number, mod).toString();

        byte[] key;
        String keyString;

        sql = "UPDATE keys SET key = ? WHERE room_id = ?";
        try (var statement = connection.prepareStatement(sql)) {
            key = MessageDigest.getInstance("MD5").digest(keyData.getBytes(StandardCharsets.UTF_8));
            keyString = new String(key, StandardCharsets.UTF_8);

            statement.setString(1, keyString);
            statement.setObject(2, roomId);

            statement.execute();
        } catch (NoSuchAlgorithmException e) {
            log.error("Failed to create key in creator, after partner accept room");
            throw new RuntimeException(e);
        }

        return keyString;
    }

    private void saveRoomLocal(UUID roomId, String number) throws SQLException {
        var sql = "INSERT INTO keys (room_id, number) VALUES (?, ?)";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, number);

            statement.execute();
        }
    }

    private void saveKeyLocal(UUID roomId, byte[] keyBytes) throws SQLException {
        var key = new String(keyBytes, StandardCharsets.UTF_8);

        var sql = "UPDATE keys SET key = ? WHERE room_id = ?";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            statement.setObject(2, roomId);

            statement.execute();
        }
    }

    private boolean safeIsExistRoom(UUID roomId) {
        try {
            return isExistRoom(roomId);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private boolean isExistRoom(UUID roomId) throws SQLException {
        var sql = "SELECT room_id FROM keys WHERE room_id = ?";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);

            var result = statement.executeQuery();
            if (result.next())
                return true;
        }

        return false;
    }


    private void safeCreateRoomForPartnerLocal(UUID roomId, String number) {
        try {
            createRoomForPartnerLocal(roomId, number);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private void createRoomForPartnerLocal(UUID roomId, String number) throws SQLException {
        var sql = "INSERT INTO keys (room_id, number) VALUES (?, ?)";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, number);

            statement.execute();
        }
    }
}
