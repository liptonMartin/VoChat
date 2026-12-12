package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.configs.Rc6Config;
import com.lipton.vochat_client.crypto.context.CryptoContext;
import com.lipton.vochat_client.crypto.models.Algorithm;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;
import com.lipton.vochat_client.database.Repository;
import com.lipton.vochat_client.dto.RoomDto;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
import com.lipton.vochat_client.handles.ChatHandle;
import com.lipton.vochat_client.models.ChatMessage;
import com.lipton.vochat_client.payloads.AcceptRoomPayload;
import com.lipton.vochat_client.payloads.MessagePayload;
import com.lipton.vochat_client.payloads.UserOfflinePayload;
import com.lipton.vochat_client.payloads.UserOnlinePayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Slf4j
public class ChatController {
    private final ObjectMapper mapper = new ObjectMapper();
    private Rc6Config config;
    private volatile CryptoContext cryptoContext;
    private final PresenceIndicator presence = new PresenceIndicator();
    private final PauseTransition deliveryTimeout = new PauseTransition(Duration.seconds(10));

    private Map<byte[], Long> loadingFiles = new HashMap<>();

    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final Repository repository;
    private final UUID roomId;
    private final String peerUsername;
    private volatile boolean active = true;
    private UUID peerId;
    private Boolean peerOnline;
    private long presenceRevision;
    private boolean checkingPresence;
    private PendingMessage pendingMessage;

    public ChatController(Application application, ChatHandle chatHandle, UUID roomId, String peerUsername) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.chatHandle = chatHandle;
        this.repository = new Repository(this.application.getConnection());
        this.roomId = roomId;
        this.peerUsername = peerUsername;
    }

    @FXML
    private Label chatLabel;

    @FXML
    private Label accountLabel;

    @FXML
    private HBox presenceRow;

    @FXML
    private Button refreshPresenceButton;

    @FXML
    private Label chatInfoLabel;

    @FXML
    private TextArea chatArea;

    @FXML
    private TextField messageField;

    @FXML
    private Button sendMessageButton;

    @FXML
    private Button attachFileButton;

    @FXML
    private void initialize() {
        chatLabel.setText(peerUsername == null ? "Чат " + roomId.toString().substring(0, 8)
                : "Чат с @" + peerUsername);
        accountLabel.setText("Вы вошли как @" + application.getUsername());
        presenceRow.getChildren().addFirst(presence);
        refreshPresenceButton.setDisable(true);
        deliveryTimeout.setOnFinished(_ -> finishSend("Доставка не подтверждена. Черновик сохранён."));
        chatInfoLabel.setText("Загрузка переписки…");
        sendMessageButton.setDisable(true);
        attachFileButton.setDisable(true);
        messageField.setDisable(true);

        processOpenChat()
                .thenRunAsync(this::loadLocalKey)
                .thenRun(() -> Platform.runLater(() -> {
                    if (active) {
                        subscribeToWs();
                        refreshPresenceButton.setDisable(false);
                        chatInfoLabel.setText(cryptoContext == null ? "Ожидаем обмен ключами" : "");
                        updateComposer();
                    }
                }))
                .exceptionally((error) -> {
                    Platform.runLater(() -> {
                        if (!active) {
                            return;
                        }
                        refreshPresenceButton.setDisable(false);
                        if (error.getCause() instanceof PartnerNotAcceptRoom) {
                            subscribeToWs();
                            chatInfoLabel.setText("Собеседник ещё не принял приглашение");
                        } else {
                            log.warn("Failed to open room {}", roomId, error);
                            chatInfoLabel.setText("Не удалось открыть чат. Вернитесь к списку и попробуйте ещё раз.");
                        }
                    });
                    return null;
                });

        sendMessageButton.setOnAction(_ -> sendMessage());
        attachFileButton.setOnAction(this::attachFile);
    }

    @FXML
    private void back() {
        active = false;
        deliveryTimeout.stop();
        application.unsubscribeToWs(roomId.toString());
        application.refreshPage(application.loadHomeView());
    }

    private void updateComposer() {
        boolean ready = cryptoContext != null || !Boolean.TRUE.equals(peerOnline) || checkingPresence || pendingMessage != null;
        sendMessageButton.setDisable(!ready);
        attachFileButton.setDisable(!ready);
        messageField.setDisable(!ready);
    }

    private void setPeerOnline(Boolean online) {
        peerOnline = online;
        presence.setOnline(online);
        updateComposer();
    }

    private void applyRoomPresence(RoomDto room, UUID userId) {
        peerId = room.peerId(userId);
        setPeerOnline(room.peerOnline(userId));
    }

    @FXML
    private void refreshPresence() {
        checkPresence(null);
    }

    private void checkPresence(Runnable ifOnline) {
        if (checkingPresence) {
            return;
        }
        checkingPresence = true;
        if (cryptoContext != null && pendingMessage == null) {
            chatInfoLabel.setText("");
        }
        refreshPresenceButton.setDisable(true);
        updateComposer();
        var revision = presenceRevision;
        var userId = application.getUserId();
        client.getRoomAsync(application.getToken(), roomId).whenComplete((room, error) -> Platform.runLater(() -> {
            if (!active) {
                return;
            }
            checkingPresence = false;
            refreshPresenceButton.setDisable(false);
            if (error != null) {
                if (revision == presenceRevision) {
                    setPeerOnline(null);
                }
                log.warn("Failed to refresh presence for room {}", roomId, error);
                chatInfoLabel.setText("Не удалось проверить статус. Попробуйте ещё раз.");
                updateComposer();
                return;
            }
            if (revision == presenceRevision) {
                applyRoomPresence(room, userId);
            }
            if (ifOnline != null && Boolean.TRUE.equals(peerOnline)) {
                ifOnline.run();
            }
            updateComposer();
        }));
    }

    private void onPeerPresence(UUID userId, boolean online) {
        Platform.runLater(() -> {
            if (active && userId.equals(peerId)) {
                presenceRevision++;
                setPeerOnline(online);
                if (!online && pendingMessage != null) {
                    finishSend("Собеседник не в сети. Черновик сохранён.");
                }
            }
        });
    }

    @FXML
    private void sendMessage() {
        var message = messageField.getText();
        if (message.isBlank() || sendMessageButton.isDisabled())
            return;

        checkPresence(() -> sendCheckedMessage(message));
    }

    @FXML
    private void attachFile(ActionEvent event) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Выберите файл");

        Node source = (Node) event.getSource();

        File file = fileChooser.showOpenDialog(source.getScene().getWindow());
        log.info("User chose the file {}", file.getAbsoluteFile());


        var createdAt = Instant.now().toEpochMilli();
        var token = application.getToken();
        pendingMessage = new PendingMessage(createdAt, "sending file");
        updateComposer();

        try {
            chatHandle
                    .sendFileAsync(token, cryptoContext, file, roomId, createdAt)
                    .whenComplete((_, error) -> Platform.runLater(() -> {
                        if (error != null) {
                            log.error("fail to send file, error: {}", error.getMessage());
                            failSend(error);
                        } else if (!Boolean.TRUE.equals(peerOnline)) {
                            finishSend("Статус собеседника изменился. Черновик сохранён.");
                        } else {
                            log.info("Файл успешно отправлен на сервер");
                            finishSend("");
                        }

                    }));
        } catch (IOException e) {
            log.error("Failed to attach file");
            finishSend("Ошибка при открытии файла");
        }
    }

    private void sendCheckedMessage(String message) {
        var current = new PendingMessage(Instant.now().toEpochMilli(), message);
        pendingMessage = current;
        updateComposer();
        chatInfoLabel.setText("");
        deliveryTimeout.playFromStart();
        var token = application.getToken();
        chatHandle
                .encryptMessageAsync(cryptoContext, message)
                .whenComplete((encrypted, error) -> Platform.runLater(() -> {
                    if (!active || pendingMessage != current) {
                        return;
                    }
                    if (error != null) {
                        failSend(error);
                    } else if (!Boolean.TRUE.equals(peerOnline)) {
                        finishSend("Статус собеседника изменился. Черновик сохранён.");
                    } else {
                        chatHandle.sendMessage(token, encrypted, roomId, current.createdAt())
                                .whenComplete((_, sendError) -> Platform.runLater(() -> {
                                    if (active && pendingMessage == current && sendError != null) {
                                        failSend(sendError);
                                    }
                                }));
                    }
                }));
    }

    private void confirmDelivery(long createdAt) {
        if (active && pendingMessage != null && pendingMessage.createdAt() == createdAt) {
            if (messageField.getText().equals(pendingMessage.text())) {
                messageField.clear();
            }
            finishSend("");
        }
    }

    private void failSend(Throwable error) {
        log.warn("Failed to send message to room {}", roomId, error);
        finishSend("Не удалось отправить сообщение. Черновик сохранён.");
    }

    private void finishSend(String status) {
        deliveryTimeout.stop();
        pendingMessage = null;
        chatInfoLabel.setText(status);
        updateComposer();
    }

    private CompletableFuture<Void> processOpenChat() {
        var userId = application.getUserId();
        var jwtToken = application.getToken();

        return client
                .getRoomAsync(application.getToken(), roomId)
                .thenComposeAsync(roomDto -> {
                    Platform.runLater(() -> {
                        if (active) {
                            applyRoomPresence(roomDto, userId);
                        }
                    });
                    if (peerUsername == null) {
                        loadPeerUsername(jwtToken, roomDto.peerId(userId));
                    }
                    return chatHandle.processOpenChat(userId, roomDto, jwtToken);
                })
                .thenComposeAsync(_ -> chatHandle.loadChat(roomId))
                .thenAcceptAsync((chatMessages) -> {
                    Platform.runLater(() -> {
                        var messages = chatMessages.stream().map(ChatMessage::toString).toList();
                        chatArea.setText(String.join("\n", messages));
                    });
                });
    }

    private void loadPeerUsername(String token, UUID peerId) {
        client.getUsersAsync(token).whenComplete((users, error) -> {
            if (error != null) {
                log.warn("Failed to load username for room {}", roomId, error);
                return;
            }
            users.stream().filter(user -> peerId.equals(user.userId())).findFirst().ifPresent(user ->
                    Platform.runLater(() -> chatLabel.setText("Чат с @" + user.username())));
        });
    }

    private void loadLocalKey() {
        try {
            var key = repository.getKey(roomId);

            if (key != null) {
                // TODO: нужно сделать выбор алгоритма на уровне создания комнаты
                // TODO: использоваь значения из комнаты, а не хардкод
                initializeConfig(Algorithm.RC6, key);
                initializeCryptoContext(EncryptMode.ECB, PaddingMode.ANSI_X923);
            }
        } catch (SQLException e) {
            throw new CompletionException(e);
        }
    }

    private void subscribeToWs() {
        application.subscribeToWs(roomId.toString(), message -> {
            if (!active) {
                return;
            }
            try {
                var wsMessage = mapper.readValue(message, WsMessage.class);
                switch (wsMessage.payload()) {
                    case MessagePayload payload -> processMessage(payload);
                    case AcceptRoomPayload(UUID id, String powPartnerNumber, String mod) ->
                            processAcceptRoomPayload(id, powPartnerNumber, mod);
                    case UserOfflinePayload payload -> onPeerPresence(payload.userId(), false);
                    case UserOnlinePayload payload -> onPeerPresence(payload.userId(), true);
                    default -> log.info("ws[{}]: skip handle {}", roomId, wsMessage.payload().getClass());
                }
            } catch (JsonProcessingException e) {
                log.error("Failed to parse server ws response: {}", e.getMessage());
                Platform.runLater(() -> chatInfoLabel.setText("Internal server error: " + e.getMessage()));
            }
        });
    }

    private void processMessage(MessagePayload payload) {
        if (payload.isFile()) {
            processFileMessage(payload);
            return;
        }
        processTextMessage(payload);
    }

    private void processFileMessage(MessagePayload payload) {
        var accumulationHash = payload.accumulationHash();
        var userHome = System.getProperty("user.home");
        var filePath = Paths.get(userHome, "Downloads", payload.filename());

        var alreadyLoaded = loadingFiles.get(accumulationHash);
        if (alreadyLoaded == null) {
            safeCreateFile(filePath);
            loadingFiles.put(accumulationHash, (long) 1);
        }

        chatHandle
                .decryptFileChunkAsync(cryptoContext, filePath, payload.currentChunk(), payload.message())
                .whenComplete((_, error) ->
                        Platform.runLater(() -> {
                            return;
                        })
                );
    }

    private void safeCreateFile(Path path) {
        try {
            Files.createFile(path);
        } catch (IOException e) {
            log.error("Failed to create file...");
            throw new RuntimeException(e);
        }
    }

    private void processTextMessage(MessagePayload payload) {
        var cipherText = payload.message();
        boolean ownMessage = Objects.equals(payload.senderId(), application.getUserId());
        if (ownMessage) {
            Platform.runLater(() -> confirmDelivery(payload.createdAt()));
        }
        var direction = ownMessage ? "outgoing" : "incoming";
        var context = cryptoContext;
        log.info("ws[{}]: received {} MESSAGE, createdAt={}, cryptoReady={}",
                roomId, direction, payload.createdAt(), context != null);
        if (context == null) {
            log.warn("ws[{}]: cannot decrypt MESSAGE before key exchange", roomId);
            return;
        }

        context.decryptAsync(cipherText).whenComplete((decryptedBytes, error) -> {
            if (error != null) {
                log.error("ws[{}]: failed to decrypt {} MESSAGE, createdAt={}",
                        roomId, direction, payload.createdAt(), error);
            } else {
                log.info("ws[{}]: decrypted {} MESSAGE, createdAt={}",
                        roomId, direction, payload.createdAt());
            }
        }).thenAccept(decryptedBytes -> {
            var decryptedMessage = new String(decryptedBytes, StandardCharsets.UTF_8);
            chatHandle.saveDecryptedMessageLocal(roomId, decryptedMessage, payload.senderUsername(), payload.createdAt());

            Platform.runLater(() -> {
                var messages = chatArea.getText();
                var newMessage = convertToPrettyMessage(decryptedMessage, payload.senderUsername(), payload.createdAt());
                var newPrettyMessage = (messages.isEmpty() ? "" : "\n") + newMessage;
                chatArea.appendText(newPrettyMessage);
                log.info("ws[{}]: displayed {} MESSAGE, createdAt={}",
                        roomId, direction, payload.createdAt());
            });
        });
    }

    private void processAcceptRoomPayload(UUID id, String powPartnerNumberString, String modString) {
        if (!roomId.equals(id)) {
            log.info("ws[{}]: skip accept room payload, because other room {}", roomId, id);
            return;
        }

        var powPartnerNumber = new BigInteger(powPartnerNumberString);
        var mod = new BigInteger(modString);
        try {
            var key = chatHandle.processPartnerAcceptRoom(roomId, powPartnerNumber, mod);
            // TODO: использоваь значения из комнаты, а не хардкод
            initializeConfig(Algorithm.RC6, key);
            initializeCryptoContext(EncryptMode.ECB, PaddingMode.ANSI_X923);
            Platform.runLater(() -> {
                chatInfoLabel.setText("");
                updateComposer();
            });
        } catch (SQLException | OperationNotSupportedException e) {
            log.error("Failed to process partner accept room: {}", e.getMessage());
        }
    }

    private void initializeConfig(Algorithm algorithm, byte[] key) {
        this.config = switch (algorithm) {
            case Algorithm.RC6 -> new Rc6Config(key);
        };
    }

    private void initializeCryptoContext(EncryptMode encryptMode, PaddingMode paddingMode) {
        if (config == null) {
            log.error("Failed to initialize crypto context, because config is null");
            throw new RuntimeException();
        }
        // FIXME: создавать случайный IV
        this.cryptoContext = new CryptoContext(this.config, encryptMode, paddingMode, new byte[16]);
    }

    private String convertToPrettyMessage(String message, String username, Long createdAt) {
        String date = Instant.ofEpochMilli(createdAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));

        return String.format("[%s] %s: %s", date, username, message);
    }

    private record PendingMessage(long createdAt, String text) {}
}
