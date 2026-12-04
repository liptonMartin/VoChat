package com.lipton.vochat_client.handles;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.diffiehellman.PrimitiveRootOfUnityGenerator;
import com.lipton.vochat_client.dto.RoomDto;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.math.BigInteger;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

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

    public CompletableFuture<RoomDto> acceptRoom(String jwtToken, UUID userId, RoomDto room) throws JsonProcessingException {
        if (room.partnerId() != userId)
            return CompletableFuture.completedFuture(room);

        if (room.powPartnerNumber() != null)
            return CompletableFuture.completedFuture(room);

        var mod = room.mod();
        var number = new BigInteger(numBits, random);
        var root = room.root();

        var powNumber = root.modPow(number, mod);

        return client.acceptRoomAsync(jwtToken, room.roomId(), room.creatorId(), powNumber, root, mod);
    }

    public void trySaveKey(UUID userId, RoomDto room) throws SQLException, OperationNotSupportedException {
        var roomId = room.roomId();
        var sql = "SELECT key, number FROM keys WHERE room_id = ?";
        ResultSet result;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, roomId.toString());

            result = statement.executeQuery();

            if (!result.next()) {
                log.error("The system version is inconsistent");
                throw new OperationNotSupportedException("The room not in SQLite local base");
            }

            var key = result.getString("key");
            if (key != null)
                return; // key exists
        }

        var number = new BigInteger(result.getString("number"));
        String key;
        if (userId == room.partnerId()) {
            var keyBigInteger = room.powNumber().modPow(number, room.mod());
            key = keyBigInteger.toString();
        } else {
            var powPartnerNumber = room.powPartnerNumber();

            if (powPartnerNumber == null) {
                log.error("Failed to save key, because the partner not accept room");
                throw new OperationNotSupportedException("Failed to save key, because the partner not accept room");
            }

            var keyBigInteger = powPartnerNumber.modPow(number, room.mod());
            key = keyBigInteger.toString();
        }
        saveKey(room, key);
    }

    private void saveKey(RoomDto room, String key) throws SQLException {
        var sql = "INSERT INTO keys (room_id, key) VALUES (?, ?)";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, room.roomId());
            statement.setString(2, key);
        }
    }

    private void saveRoomLocal(UUID roomId, String number) throws SQLException {
        var sql = "INSERT INTO keys (room_id, number) VALUES (?, ?)";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, number);
        }
    }
}
