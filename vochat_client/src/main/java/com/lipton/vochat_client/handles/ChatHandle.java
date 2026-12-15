package com.lipton.vochat_client.handles;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.common.hash.Hashing;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.context.CryptoContext;
import com.lipton.vochat_client.crypto.diffiehellman.PrimitiveRootOfUnityGenerator;
import com.lipton.vochat_client.crypto.models.Algorithm;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;
import com.lipton.vochat_client.dto.RoomDto;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
import com.lipton.vochat_client.models.ChatMessage;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

@Slf4j
public class ChatHandle {
    private final VoChatClient client;
    private final Connection connection;

    private final Random random = new Random();
    private final int numBits = 512;

    private final int CHUNK_SIZE_BYTES = 4 * 1024;
    private final int THREAD_COUNT = 8;

    public ChatHandle(VoChatClient client, Connection connection) {
        this.client = client;
        this.connection = connection;
    }

    public CompletableFuture<Void> createRoom(
            String jwtToken, UUID partnerId, Algorithm algorithm, EncryptMode encryptMode, PaddingMode paddingMode
    ) throws JsonProcessingException {
        var mod = BigInteger.probablePrime(numBits, random);
        var number = new BigInteger(numBits, random);
        var root = PrimitiveRootOfUnityGenerator.generateFirst(mod, true);

        var powNumber = root.modPow(number, mod);

        return client
                .createRoomAsync(jwtToken, partnerId, powNumber, root, mod, algorithm, encryptMode, paddingMode)
                .thenAccept(response -> {
                    try {
                        saveRoomLocal(response.roomId(), number.toString());
                    } catch (SQLException e) {
                        // TODO: remove room from server
                        throw new CompletionException("Failed to save created room to local database", e);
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
        String numberString;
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

            numberString = result.getString("number");
        } catch (OperationNotSupportedException e) {
            throw new CompletionException(e);
        }

        var number = new BigInteger(numberString);
        var powPartnerNumber = roomDto.powPartnerNumber();
        var mod = roomDto.mod();
        var keyData = powPartnerNumber.modPow(number, mod).toString();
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

        if (safeIsExistRoom(roomId))
            return CompletableFuture.completedFuture(null);

        var number = new BigInteger(numBits, random);

        var root = roomDto.root();
        var mod = roomDto.mod();
        var powNumberPartner = root.modPow(number, mod);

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
        var getMessagesSql = "SELECT message, sender_username, created_at, is_file FROM messages WHERE room_id = ? LIMIT 50";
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
                var isFile = messagesResult.getBoolean("is_file");

                var chatMessage = new ChatMessage(message, senderUsername, createdAt, isFile);
                messages.add(chatMessage);
            }

            return CompletableFuture.completedFuture(messages);
        } catch (SQLException | OperationNotSupportedException e) {
            throw new CompletionException(e);
        }
    }

    public CompletableFuture<byte[]> encryptMessageAsync(
            CryptoContext context, String message, byte[] initializationVector
    ) {
        var bytes = message.getBytes(StandardCharsets.UTF_8);
        return context.encryptAsync(bytes, initializationVector);
    }

    public CompletableFuture<Void> sendMessage(
            String token, byte[] encrypted, UUID roomId, long createdAt, byte[] initializationVector
    ) {
        try {
            var accumulationHash = createAccumulationHash("message", createdAt, roomId);
            return client.sendTextMessage(token, roomId, encrypted, createdAt, accumulationHash, initializationVector);
        } catch (JsonProcessingException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    public CompletableFuture<Void> sendFileAsync(
            String token, CryptoContext context, File file, UUID roomId, long createdAt,
            byte[] accumulationHash, AtomicBoolean cancelled, BiConsumer<Long, Long> progress
    ) {
        return CompletableFuture.runAsync(() ->
                safeProcessFileByChunks(token, context, file, roomId, createdAt, accumulationHash, cancelled, progress));
    }

    private void safeProcessFileByChunks(
            String token,
            CryptoContext context,
            File file,
            UUID roomId,
            long createdAt,
            byte[] accumulationHash,
            AtomicBoolean cancelled,
            BiConsumer<Long, Long> progress
    ) {
        try (
                var executor = Executors.newFixedThreadPool(THREAD_COUNT);
                var channel = FileChannel.open(file.toPath(), StandardOpenOption.READ)
        ) {
            processFileByChunks(token, context, roomId, createdAt, accumulationHash, file.getName(), executor, channel, cancelled, progress);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CompletionException(e);
        } catch (ExecutionException | IOException e) {
            log.error("failed to encrypt and send file: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private void processFileByChunks(
            String token, CryptoContext context, UUID roomId, long createdAt, byte[] accumulationHash,
            String filename, ExecutorService executor, FileChannel channel, AtomicBoolean cancelled,
            BiConsumer<Long, Long> progress
    ) throws ExecutionException, InterruptedException, IOException {
        var chunkNumberAtomic = new AtomicLong(0);
        var fileSize = channel.size();
        var chunkCount = (long) Math.ceil(fileSize / (double) CHUNK_SIZE_BYTES);
        var sentChunks = new AtomicLong();
        var failed = new AtomicBoolean(false);
        progress.accept(0L, chunkCount);

        List<CompletableFuture<Void>> readers = new ArrayList<>();

        for (int i = 0; i < THREAD_COUNT; ++i) {
            var reader = CompletableFuture.runAsync(() -> {
                var buffer = ByteBuffer.allocate(CHUNK_SIZE_BYTES);

                while (!failed.get() && !cancelled.get()) {
                    var chunkNumber = chunkNumberAtomic.getAndAdd(1);
                    if (chunkNumber >= chunkCount)
                        break;
                    var offset = chunkNumber * CHUNK_SIZE_BYTES;

                    buffer.clear();
                    var endFile = Math.min(fileSize - offset, CHUNK_SIZE_BYTES);
                    buffer.limit((int) endFile);

                    while (buffer.hasRemaining()) {
                        int read;
                        try {
                            read = channel.read(buffer, offset + buffer.position());
                        } catch (IOException e) {
                            failed.set(true);
                            log.error("Error while reading file {}", e.getMessage());
                            throw new RuntimeException(e);
                        }
                        if (read == -1) {
                            failed.set(true);
                            log.error("Unknown error while reading file");
                            throw new RuntimeException();
                        }
                    }

                    buffer.flip();

                    try {
                        processChunk(
                                token,
                                context,
                                roomId,
                                createdAt,
                                buffer,
                                filename,
                                accumulationHash,
                                chunkNumber,
                                chunkCount
                        ).thenRun(() -> progress.accept(sentChunks.incrementAndGet(), chunkCount)).get();
                    } catch (InterruptedException e) {
                        failed.set(true);
                        Thread.currentThread().interrupt();
                        throw new CompletionException(e);
                    } catch (Exception e) {
                        failed.set(true);
                        throw new CompletionException(e);
                    }
                }
            }, executor);

            readers.add(reader);
        }

        CompletableFuture.allOf(readers.toArray(CompletableFuture<?>[]::new)).get();
    }

    private CompletableFuture<Void> processChunk(
            String token,
            CryptoContext context,
            UUID roomId,
            long createdAt,
            ByteBuffer buffer,
            String filename,
            byte[] accumulationHash,
            long chunkNumber,
            long chunkCount
    ) {
        var bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        var initializationVector = context.newInitializationVector();
        return context.encryptAsync(bytes, initializationVector).thenCompose(encrypted -> {
            try {
                return client.sendFileMessage(
                        token, roomId, encrypted, filename, createdAt, accumulationHash, chunkNumber, chunkCount,
                        initializationVector
                );
            } catch (JsonProcessingException e) {
                log.error("Failed to serialize payload");
                throw new RuntimeException(e);
            }
        });
    }

    public CompletableFuture<Void> decryptFileChunkAsync(
            CryptoContext context, Path filePath, int chunkNumber, int chunkCount, byte[] cipherText,
            byte[] initializationVector
    ) {
        return context.decryptAsync(cipherText, initializationVector).thenAccept(decrypted -> {
            boolean last = chunkNumber == chunkCount - 1;
            if (decrypted.length > CHUNK_SIZE_BYTES || (!last && decrypted.length != CHUNK_SIZE_BYTES)
                    || (decrypted.length == 0 && chunkCount != 1)) {
                throw new IllegalArgumentException("Invalid decrypted file chunk size");
            }
            try (var channel = FileChannel.open(filePath, StandardOpenOption.WRITE)) {
                var offset = (long) chunkNumber * CHUNK_SIZE_BYTES;
                var buffer = ByteBuffer.wrap(decrypted);

                while (buffer.hasRemaining()) {
                    offset += channel.write(buffer, offset);
                }
            } catch (IOException e) {
                log.error("Failed to open file: {}", e.getMessage());
                throw new RuntimeException(e);
            }
        });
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
            log.error("Room {}: failed to save MESSAGE to SQLite, createdAt={}", roomId, createdAt, e);
            throw new RuntimeException(e);
        }
    }

    public void saveFileLocal(UUID roomId, Path path, String senderUsername, Long createdAt) {
        var sql = """
                INSERT INTO messages
                (room_id, message, sender_username, created_at, is_file)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, path.toString());
            statement.setString(3, senderUsername);
            statement.setLong(4, createdAt);
            statement.setBoolean(5, true);

            statement.execute();
        } catch (SQLException e) {
            log.error("Room: {}. Failed to save file local", roomId);
            throw new RuntimeException(e);
        }

    }


    public byte[] processPartnerAcceptRoom(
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

        sql = "UPDATE keys SET key = ? WHERE room_id = ?";
        try (var statement = connection.prepareStatement(sql)) {
            key = MessageDigest.getInstance("MD5").digest(keyData.getBytes(StandardCharsets.UTF_8));

            statement.setBytes(1, key);
            statement.setObject(2, roomId);

            statement.execute();
        } catch (NoSuchAlgorithmException e) {
            log.error("Failed to create key in creator, after partner accept room");
            throw new RuntimeException(e);
        }

        return key;
    }

    private void saveRoomLocal(UUID roomId, String number) throws SQLException {
        var sql = "INSERT INTO keys (room_id, number) VALUES (?, ?)";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, roomId);
            statement.setString(2, number);

            statement.execute();
        }
    }

    private void saveKeyLocal(UUID roomId, byte[] key) throws SQLException {
        var sql = "UPDATE keys SET key = ? WHERE room_id = ?";

        try (var statement = connection.prepareStatement(sql)) {
            statement.setBytes(1, key);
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

    public byte[] createAccumulationHash(String name, long createdAt, UUID roomId) {
        return Hashing.murmur3_128()
                .newHasher()
                .putUnencodedChars(name)
                .putLong(createdAt)
                .putUnencodedChars(roomId.toString())
                .hash()
                .asBytes();
    }
}
