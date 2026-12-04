package com.lipton.vochat_client.handles;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.diffiehellman.PrimitiveRootOfUnityGenerator;
import com.lipton.vochat_client.dto.RoomDto;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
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

    public void processOpenChat(
            UUID userId, RoomDto roomDto, String jwtToken
    ) throws JsonProcessingException, SQLException, OperationNotSupportedException, PartnerNotAcceptRoom {
        var creatorId = roomDto.creatorId();

        if (userId == creatorId) {
            processOpenChatCreator(roomDto);
        }

        processOpenChatPartner(roomDto, jwtToken);
    }

    private void processOpenChatCreator(
            RoomDto roomDto
    ) throws SQLException, OperationNotSupportedException, PartnerNotAcceptRoom {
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
        }

        var bigIntegerNumber = new BigInteger(number);
        var key = bigIntegerNumber.modPow(roomDto.powPartnerNumber(), roomDto.mod()).toString();

        saveKeyLocal(roomDto.roomId(), key);
    }

    private void processOpenChatPartner(
            RoomDto roomDto, String jwtToken
    ) throws JsonProcessingException, SQLException {
        var roomId = roomDto.roomId();

        var number = new BigInteger(numBits, random);

        var root = roomDto.root();
        var mod = roomDto.mod();
        var powNumberPartner = root.modPow(number, mod);

        client.acceptRoomAsync(jwtToken, roomId, roomDto.creatorId(), powNumberPartner, root, mod).join();

        var powNumber = roomDto.powNumber();
        var key = powNumber.modPow(number, mod).toString();
        saveKeyLocal(roomId, key);
    }

    private void saveRoomLocal(UUID roomId, String number) throws SQLException {
        var sql = "INSERT INTO keys (room_id, number) VALUES (?, ?)";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, number);
        }
    }

    private void saveKeyLocal(UUID roomId, String key) throws SQLException {
        var sql = "UPDATE keys SET key = ? WHERE room_id = ?";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            statement.setObject(2, roomId);

            statement.execute();
        }
    }
}
