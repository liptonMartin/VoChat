package com.lipton.vochat_client.handles;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.configs.Rc6Config;
import com.lipton.vochat_client.crypto.configs.SerpentConfig;
import com.lipton.vochat_client.crypto.context.CryptoContext;
import com.lipton.vochat_client.database.Repository;
import com.lipton.vochat_client.payloads.CancelSendingFilePayload;
import com.lipton.vochat_client.payloads.MessagePayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.application.Platform;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

@Slf4j
public class MessageHandler {
    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final Repository repository;
    private final ObjectMapper mapper = new ObjectMapper();
    private final UUID userId;
    private final String token;

    private final Map<UUID, CryptoContext> contexts = new ConcurrentHashMap<>();
    private final Map<UUID, CompletableFuture<CryptoContext>> contextTasks = new ConcurrentHashMap<>();

    private final Map<String, Path> downloadPaths = new HashMap<>();
    private final Map<String, Integer> downloadTotals = new HashMap<>();
    private final Map<String, Integer> downloadWritten = new HashMap<>();
    private final Set<String> cancelledDownloads = new HashSet<>();

    @Setter
    private volatile IncomingChatListener listener;

    public MessageHandler(Application application, VoChatClient client, Connection connection) {
        this.application = application;
        this.client = client;
        this.chatHandle = new ChatHandle(client, connection);
        this.repository = new Repository(connection);
        this.userId = application.getUserId();
        this.token = application.getToken();
    }

    public void start() {
        application.subscribeToWs("message_handler_key", this::onMessage);
    }

    public void clearListener(IncomingChatListener listener) {
        if (this.listener == listener) {
            this.listener = null;
        }
    }

    public void rememberContext(UUID roomId, CryptoContext context) {
        contexts.put(roomId, context);
    }

    private void onMessage(String message) {
        try {
            var wsMessage = mapper.readValue(message, WsMessage.class);
            switch (wsMessage.payload()) {
                case MessagePayload payload -> {
                    if (payload.isFile()) {
                        Platform.runLater(() -> processFileMessage(payload));
                    } else {
                        processTextMessage(payload);
                    }
                }
                case CancelSendingFilePayload payload ->
                        Platform.runLater(() -> processCancelSendingFile(payload));
                default -> {}
            }
        } catch (JsonProcessingException e) {
            log.warn("Failed to parse server ws message", e);
        }
    }

    private void processTextMessage(MessagePayload payload) {
        var roomId = payload.roomId();
        ensureContext(roomId, context -> {
            context.decryptAsync(payload.message(), payload.initializationVector())
                    .whenComplete((decryptedBytes, error) -> {
                        if (error != null) {
                            log.error("Failed to decrypt message in room {}", roomId, error);
                        }
                    })
                    .thenAccept(decryptedBytes -> {
                        var text = new String(decryptedBytes, StandardCharsets.UTF_8);
                        chatHandle.saveDecryptedMessageLocal(
                                roomId, text, payload.senderUsername(), payload.createdAt());
                        var current = listener;
                        if (current != null && current.roomId().equals(roomId)) {
                            current.onTextMessage(
                                    payload.senderId(), text, payload.senderUsername(), payload.createdAt());
                        }
                    });
        });
    }

    private void processFileMessage(MessagePayload payload) {
        var roomId = payload.roomId();
        if (Objects.equals(payload.senderId(), userId)) {
            return;
        }
        ensureContext(roomId, context -> Platform.runLater(() -> handleFileChunk(context, payload)));
    }

    private void handleFileChunk(CryptoContext context, MessagePayload payload) {
        var roomId = payload.roomId();
        int index = payload.currentChunk();
        int total = payload.chunkCount();
        if (payload.accumulationHash() == null || payload.accumulationHash().length != 16
                || total <= 0 || index < 0 || index >= total) {
            log.warn("Invalid file chunk in room {}", roomId);
            return;
        }
        var id = HexFormat.of().formatHex(payload.accumulationHash());
        if (cancelledDownloads.contains(id)) {
            return;
        }
        var filename = payload.filename();
        if (filename == null || filename.isBlank() || filename.equals(".") || filename.equals("..")
                || filename.contains("/") || filename.contains("\\") || filename.contains(":")) {
            log.warn("Invalid file name in room {}", roomId);
            return;
        }
        if (!downloadPaths.containsKey(id)) {
            try {
                var path = createDownloadFile(filename);
                downloadPaths.put(id, path);
            } catch (IOException | IllegalArgumentException e) {
                log.warn("Failed to create download in room {}", roomId, e);
                return;
            }
            downloadTotals.put(id, total);
            downloadWritten.put(id, 0);
        }

        var file = downloadPaths.get(id);
        chatHandle.decryptFileChunkAsync(context, file, index, total, payload.message(), payload.initializationVector())
                .whenComplete((_, error) -> Platform.runLater(() -> {
                    var written = downloadWritten.get(id);
                    if (written == null) {
                        return;
                    }
                    if (error != null) {
                        log.warn("Failed to receive file chunk in room {}", roomId, error);
                        var current = listener;
                        if (current != null && current.roomId().equals(roomId)) {
                            current.onFileError(id, filename, written, total);
                        }
                        return;
                    }
                    written++;
                    if (written == total) {
                        downloadPaths.remove(id);
                        downloadTotals.remove(id);
                        downloadWritten.remove(id);
                        chatHandle.saveFileLocal(roomId, file, payload.senderUsername(), payload.createdAt());
                        var current = listener;
                        if (current != null && current.roomId().equals(roomId)) {
                            current.onFileCompleted(id, file, payload.senderUsername(), payload.createdAt());
                        }
                    } else {
                        downloadWritten.put(id, written);
                        var current = listener;
                        if (current != null && current.roomId().equals(roomId)) {
                            current.onFileProgress(id, filename, written, total);
                        }
                    }
                }));
    }

    private void processCancelSendingFile(CancelSendingFilePayload payload) {
        if (payload.accumulationHash() == null) {
            return;
        }
        var id = HexFormat.of().formatHex(payload.accumulationHash());
        cancelledDownloads.add(id);
        var file = downloadPaths.remove(id);
        downloadTotals.remove(id);
        downloadWritten.remove(id);
        if (file != null) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                log.warn("Failed to delete cancelled download in room {}", payload.roomId(), e);
            }
        }
        var current = listener;
        if (current != null && current.roomId().equals(payload.roomId())) {
            current.onFileCancelled(id);
        }
    }

    private void ensureContext(UUID roomId, Consumer<CryptoContext> onReady) {
        var context = contexts.get(roomId);
        if (context != null) {
            onReady.accept(context);
            return;
        }
        var task = contextTasks.computeIfAbsent(roomId, this::loadContext);
        task.whenComplete((loaded, error) -> {
            contextTasks.remove(roomId);
            if (error != null) {
                log.warn("Failed to prepare crypto context for room {}", roomId, error);
                return;
            }
            contexts.put(roomId, loaded);
            onReady.accept(loaded);
        });
    }

    private CompletableFuture<CryptoContext> loadContext(UUID roomId) {
        return client.getRoomAsync(token, roomId)
                .thenCompose(room -> chatHandle.processOpenChat(userId, room, token).thenApply(_ -> room))
                .thenApply(room -> {
                    try {
                        var key = repository.getKey(roomId);
                        if (key == null) {
                            throw new IllegalStateException("Key not found for room " + roomId);
                        }
                        var config = switch (room.algorithm()) {
                            case RC6 -> new Rc6Config(key);
                            case SERPENT -> new SerpentConfig(key);
                        };
                        return new CryptoContext(config, room.encryptMode(), room.paddingMode());
                    } catch (SQLException e) {
                        throw new CompletionException(e);
                    }
                });
    }

    private Path createDownloadFile(String filename) throws IOException {
        var directory = Files.createDirectories(Path.of(System.getProperty("user.home"), "Downloads", "VoChat"));
        return createUniqueFile(filename, directory);
    }

    private Path createUniqueFile(String filename, Path directory) throws IOException {
        int extensionStart = filename.lastIndexOf('.');
        var basename = extensionStart > 0 ? filename.substring(0, extensionStart) : filename;
        var extension = extensionStart > 0 ? filename.substring(extensionStart) : "";

        var counter = 0;
        while (true) {
            var uniqueFilename = counter == 0 ? filename : basename + "(" + counter + ")" + extension;
            try {
                return Files.createFile(directory.resolve(uniqueFilename));
            } catch (FileAlreadyExistsException e) {
                ++counter;
            }
        }
    }
}
