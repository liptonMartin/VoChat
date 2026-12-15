package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.crypto.configs.Config;
import com.lipton.vochat_client.crypto.configs.Rc6Config;
import com.lipton.vochat_client.crypto.configs.SerpentConfig;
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
import com.lipton.vochat_client.payloads.CancelSendingFilePayload;
import com.lipton.vochat_client.payloads.DeleteRoomPayload;
import com.lipton.vochat_client.payloads.MessagePayload;
import com.lipton.vochat_client.payloads.UserOfflinePayload;
import com.lipton.vochat_client.payloads.UserOnlinePayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.application.Platform;
import javafx.beans.property.SimpleLongProperty;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public class ChatController {
    private final ObjectMapper mapper = new ObjectMapper();
    private Config config;
    private volatile CryptoContext cryptoContext;
    private final PresenceIndicator presence = new PresenceIndicator();

    private final Map<String, Path> downloadPaths = new HashMap<>();
    private final Map<String, Label> downloadRows = new HashMap<>();
    private final Map<String, Integer> downloadTotals = new HashMap<>();
    private final Map<String, Integer> downloadWritten = new HashMap<>();
    private final Map<String, Set<Integer>> downloadChunks = new HashMap<>();
    private final Set<String> cancelledDownloads = new HashSet<>();

    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final Repository repository;
    private final UUID roomId;
    private final String peerUsername;
    private volatile boolean active = true;

    @FXML
    private Button deleteRoomButton;
    private UUID peerId;
    private Boolean peerOnline;
    private long presenceRevision;
    private boolean checkingPresence;
    private PendingMessage pendingMessage;

    private Algorithm algorithm;
    private EncryptMode encryptMode;
    private PaddingMode paddingMode;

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
    private Label cryptoDetailsLabel;

    @FXML
    private Label chatInfoLabel;

    @FXML
    private ScrollPane chatScroll;

    @FXML
    private VBox chatMessages;

    @FXML
    private Label emptyChatLabel;

    @FXML
    private TitledPane incomingFilesPane;

    @FXML
    private TitledPane outgoingFilesPane;

    @FXML
    private VBox incomingFileRows;

    @FXML
    private VBox outgoingFileRows;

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
        chatInfoLabel.setText("Загрузка переписки…");
        sendMessageButton.setDisable(true);
        attachFileButton.setDisable(true);
        messageField.setDisable(true);
        chatMessages.heightProperty().addListener((_, _, _) -> chatScroll.setVvalue(1));
        cryptoDetailsLabel.managedProperty().bind(cryptoDetailsLabel.visibleProperty());
        incomingFilesPane.managedProperty().bind(incomingFilesPane.visibleProperty());
        outgoingFilesPane.managedProperty().bind(outgoingFilesPane.visibleProperty());

        subscribeToWs();
        processOpenChat()
                .thenRunAsync(this::loadLocalKey)
                .thenRun(() -> Platform.runLater(() -> {
                    if (active) {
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
        application.unsubscribeToWs(roomId.toString());
        application.refreshPage(application.loadHomeView());
    }

    @FXML
    private void deleteRoom() {
        deleteRoomButton.setDisable(true);
        client.deleteRoomAsync(application.getToken(), roomId).whenComplete((_, error) -> Platform.runLater(() -> {
            if (error != null) {
                if (active) {
                    deleteRoomButton.setDisable(false);
                    chatInfoLabel.setText("Не удалось удалить чат.");
                }
                return;
            }
            showRoomDeleted(true);
        }));
    }

    private void showRoomDeleted(boolean deletedByMe) {
        if (!active) {
            return;
        }
        active = false;
        application.unsubscribeToWs(roomId.toString());
        chatInfoLabel.setText(deletedByMe ? "Вы удалили комнату" : "Другой пользователь удалил комнату");
        incomingFilesPane.setVisible(false);
        outgoingFilesPane.setVisible(false);
        refreshPresenceButton.setDisable(true);
        deleteRoomButton.setDisable(true);
        updateComposer();
    }

    private void updateComposer() {
        boolean ready = active && (cryptoContext != null || !Boolean.TRUE.equals(peerOnline)
                || checkingPresence || pendingMessage != null);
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
        if (file != null) {
            checkPresence(() -> sendFile(file));
        }
    }

    private void sendFile(File file) {
        var createdAt = Instant.now().toEpochMilli();
        var accumulationHash = chatHandle.createAccumulationHash(file.getName(), createdAt, roomId);
        var cancelled = new AtomicBoolean(false);
        var sent = new SimpleLongProperty();
        var label = new Label(file.getName() + " · Подготовка…");
        label.setWrapText(true);
        var cancelButton = new Button("Отмена");
        var row = new HBox(8, label, cancelButton);
        outgoingFileRows.getChildren().add(row);
        outgoingFilesPane.setVisible(true);
        cancelButton.setOnAction(_ -> {
            cancelled.set(true);
            cancelButton.setDisable(true);
            label.setText(file.getName() + " · Отмена…");
            client.cancelFileSendingAsync(application.getToken(), roomId, accumulationHash)
                    .whenComplete((_, error) -> Platform.runLater(() -> {
                        if (!active) {
                            return;
                        }
                        if (error != null) {
                            log.warn("Failed to cancel file sending in room {}", roomId, error);
                            chatInfoLabel.setText("Не удалось отменить отправку файла.");
                        }
                        removeTransferRow(outgoingFilesPane, outgoingFileRows, row);
                    }));
        });
        chatHandle
                .sendFileAsync(application.getToken(), cryptoContext, file, roomId, createdAt,
                        accumulationHash, cancelled,
                        (count, total) -> Platform.runLater(() -> {
                            if (!cancelled.get() && count >= sent.get()) {
                                sent.set(count);
                                label.setText(file.getName() + " · " + count + " / " + total);
                            }
                        }))
                .whenComplete((_, error) ->
                {
                    if (cancelled.get()) {
                        Platform.runLater(() -> {
                            if (!active) {
                                return;
                            }
                            removeTransferRow(outgoingFilesPane, outgoingFileRows, row);
                        });
                        return;
                    }
                    if (error != null) {
                        Platform.runLater(() -> {
                            if (!active) {
                                return;
                            }
                            log.warn("Failed to send file in room {}", roomId, error);
                            label.setText(label.getText() + " · Ошибка отправки");
                        });
                        return;
                    }
                    chatHandle.saveFileLocal(roomId, file.toPath(), application.getUsername(), createdAt);
                    Platform.runLater(() -> {
                        if (!active) {
                            return;
                        }
                        removeTransferRow(outgoingFilesPane, outgoingFileRows, row);
                        addFileMessage(file.toPath(), application.getUsername(), createdAt);
                    });
                });
    }

    private void sendCheckedMessage(String message) {
        var current = new PendingMessage(Instant.now().toEpochMilli(), message);
        pendingMessage = current;
        updateComposer();
        chatInfoLabel.setText("");
        var token = application.getToken();
        var context = cryptoContext;
        var initializationVector = context.newInitializationVector();
        chatHandle
                .encryptMessageAsync(context, message, initializationVector)
                .whenComplete((encrypted, error) -> Platform.runLater(() -> {
                    if (!active || pendingMessage != current) {
                        return;
                    }
                    if (error != null) {
                        failSend(error);
                    } else if (!Boolean.TRUE.equals(peerOnline)) {
                        finishSend("Статус собеседника изменился. Черновик сохранён.");
                    } else {
                        chatHandle.sendMessage(token, encrypted, roomId, current.createdAt(), initializationVector)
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
                            cryptoDetailsLabel.setText("Алгоритм %s · Режим шифрования %s · Дополнение %s".formatted(
                                    Objects.toString(roomDto.algorithm(), "—"),
                                    Objects.toString(roomDto.encryptMode(), "—"),
                                    Objects.toString(roomDto.paddingMode(), "—")
                            ));
                            cryptoDetailsLabel.setVisible(true);
                        }
                    });
                    this.algorithm = roomDto.algorithm();
                    this.encryptMode = roomDto.encryptMode();
                    this.paddingMode = roomDto.paddingMode();
                    if (peerUsername == null) {
                        loadPeerUsername(jwtToken, roomDto.peerId(userId));
                    }
                    return chatHandle.processOpenChat(userId, roomDto, jwtToken);
                })
                .thenComposeAsync(_ -> chatHandle.loadChat(roomId))
                .thenAcceptAsync((chatMessages) -> {
                    Platform.runLater(() -> {
                        if (active) {
                            chatMessages.forEach(this::addMessage);
                        }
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
                initializeConfig(algorithm, key);
                initializeCryptoContext(encryptMode, paddingMode);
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
                if (wsMessage.payload() instanceof DeleteRoomPayload payload) {
                    if (roomId.equals(payload.roomId())) {
                        boolean deletedByMe = payload.deletedBy().equals(application.getUserId());
                        Platform.runLater(() -> showRoomDeleted(deletedByMe));
                    }
                    return;
                }
                switch (wsMessage.payload()) {
                    case MessagePayload payload -> processMessage(payload);
                    case CancelSendingFilePayload payload ->
                            Platform.runLater(() -> processCancelSendingFile(payload));
                    case AcceptRoomPayload(UUID id, String powPartnerNumber, String mod) ->
                            processAcceptRoomPayload(id, powPartnerNumber, mod);
                    case UserOfflinePayload payload -> onPeerPresence(payload.userId(), false);
                    case UserOnlinePayload payload -> onPeerPresence(payload.userId(), true);
                    default -> log.info("ws[{}]: skip handle {}", roomId, wsMessage.payload().getClass());
                }
            } catch (JsonProcessingException e) {
                log.error("Failed to parse server ws response: {}", e.getMessage());
                Platform.runLater(() -> {
                    if (active) {
                        chatInfoLabel.setText("Internal server error: " + e.getMessage());
                    }
                });
            }
        });
    }

    private void processMessage(MessagePayload payload) {
        if (payload.isFile()) {
            if (Objects.equals(payload.senderId(), application.getUserId())) {
                return;
            }
            Platform.runLater(() -> processFileMessage(payload));
            return;
        }
        processTextMessage(payload);
    }

    private void processFileMessage(MessagePayload payload) {
        var context = cryptoContext;
        if (!active || !roomId.equals(payload.roomId())
                || Objects.equals(payload.senderId(), application.getUserId())) {
            return;
        }
        int index = payload.currentChunk();
        int total = payload.chunkCount();
        if (context == null || payload.accumulationHash() == null || payload.accumulationHash().length != 16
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
            chatInfoLabel.setText("Получено недопустимое имя файла.");
            return;
        }

        if (!downloadPaths.containsKey(id)) {
            String newFilename;
            try {
                var path = createDownloadFile(filename);
                newFilename = path.toFile().getName();
                downloadPaths.put(id, path);
            } catch (IOException | IllegalArgumentException e) {
                log.warn("Failed to create download in room {}", roomId, e);
                chatInfoLabel.setText("Не удалось создать файл для загрузки.");
                return;
            }
            downloadRows.put(id, addTransferRow(incomingFilesPane, incomingFileRows, newFilename + " · 0 / " + total));
            downloadTotals.put(id, total);
            downloadWritten.put(id, 0);
            downloadChunks.put(id, new HashSet<>());
        }

        var file = downloadPaths.get(id);
        var row = downloadRows.get(id);
        var chunks = downloadChunks.get(id);

        chatHandle.decryptFileChunkAsync(context, file, index, total, payload.message(), payload.initializationVector())
                .whenComplete((_, error) -> Platform.runLater(() -> {
                    var written = downloadWritten.get(id);
                    if (written == null) {
                        return;
                    }
                    if (error != null) {
                        chunks.remove(index);
                        row.setText(filename + " · " + written + " / " + total + " · Ошибка загрузки");
                        log.warn("Failed to receive file chunk in room {}", roomId, error);
                        return;
                    }
                    written++;
                    if (written == total) {
                        downloadRows.remove(id);
                        downloadTotals.remove(id);
                        downloadWritten.remove(id);
                        downloadChunks.remove(id);
                        removeTransferRow(incomingFilesPane, incomingFileRows, row);
                        if (active) {
                            addFileMessage(file, payload.senderUsername(), payload.createdAt());
                        }
                        CompletableFuture.runAsync(() ->
                                chatHandle.saveFileLocal(roomId, file, payload.senderUsername(), payload.createdAt()));
                    } else {
                        downloadWritten.put(id, written);
                        row.setText(filename + " · " + written + " / " + total);
                    }
                }));
    }

    private void processCancelSendingFile(CancelSendingFilePayload payload) {
        if (!active || !roomId.equals(payload.roomId()) || payload.accumulationHash() == null) {
            return;
        }
        var id = HexFormat.of().formatHex(payload.accumulationHash());
        cancelledDownloads.add(id);
        var file = downloadPaths.remove(id);
        var row = downloadRows.remove(id);
        downloadTotals.remove(id);
        downloadWritten.remove(id);
        downloadChunks.remove(id);
        if (row != null) {
            removeTransferRow(incomingFilesPane, incomingFileRows, row);
        }
        if (file != null) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                log.warn("Failed to delete cancelled download in room {}", roomId, e);
            }
        }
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

    private Label addTransferRow(TitledPane pane, VBox rows, String status) {
        var row = new Label(status);
        row.setWrapText(true);
        rows.getChildren().add(row);
        pane.setVisible(true);
        return row;
    }

    private void removeTransferRow(TitledPane pane, VBox rows, Node row) {
        rows.getChildren().remove(row);
        pane.setVisible(!rows.getChildren().isEmpty());
    }

    private void addMessage(ChatMessage message) {
        if (message.isFile()) {
            var path = Path.of(message.message());
            addFileMessage(path, message.senderUsername(), message.createdAt());
            return;
        }
        addTextMessage(message.toString());
    }

    private void addTextMessage(String message) {
        var label = new Label(message);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        addChatRow(label);
    }

    private void addFileMessage(Path file, String username, long createdAt) {
        if (Files.notExists(file)) {
            addTextMessage(convertToPrettyMessage(
                    "Файл не найден или удалён: " + file.toAbsolutePath(), username, createdAt));
            return;
        }

        var filename = file.getFileName().toString();
        var link = new Hyperlink(filename);
        link.setWrapText(true);
        link.setTooltip(new Tooltip("Показать папку файла"));
        link.setOnAction(_ -> {
            try {
                var desktop = Desktop.getDesktop();
                if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR) && Files.exists(file)) {
                    desktop.browseFileDirectory(file.toFile());
                } else {
                    desktop.open(file.toAbsolutePath().getParent().toFile());
                }
            } catch (IOException | IllegalArgumentException | UnsupportedOperationException e) {
                log.warn("Failed to open file folder {}", file, e);
                chatInfoLabel.setText("Не удалось открыть папку файла.");
            }
        });
        var label = new Label(convertToPrettyMessage("", username, createdAt));
        label.setGraphic(link);
        label.setContentDisplay(ContentDisplay.RIGHT);

        var name = filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".png") || name.endsWith(".jpg")) {
            var image = new Image(file.toUri().toString(), 320, 240, true, true);
            if (image.isError()) {
                var error = new Label("Не удалось открыть изображение: " + file.toAbsolutePath());
                error.setWrapText(true);
                addChatRow(new VBox(4, label, error));
            } else {
                addChatRow(new VBox(4, label, new ImageView(image)));
            }
            return;
        }

        addChatRow(label);
    }

    private void addChatRow(Node row) {
        chatMessages.getChildren().remove(emptyChatLabel);
        chatMessages.getChildren().add(row);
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

        context.decryptAsync(cipherText, payload.initializationVector()).whenComplete((decryptedBytes, error) -> {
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
                if (!active) {
                    return;
                }
                addTextMessage(convertToPrettyMessage(decryptedMessage, payload.senderUsername(), payload.createdAt()));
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
            initializeConfig(algorithm, key);
            initializeCryptoContext(encryptMode, paddingMode);
            Platform.runLater(() -> {
                if (active) {
                    chatInfoLabel.setText("");
                    updateComposer();
                }
            });
        } catch (SQLException | OperationNotSupportedException e) {
            log.error("Failed to process partner accept room: {}", e.getMessage());
        }
    }

    private void initializeConfig(Algorithm algorithm, byte[] key) {
        this.config = switch (algorithm) {
            case Algorithm.RC6 -> new Rc6Config(key);
            case Algorithm.SERPENT -> new SerpentConfig(key);
        };
    }

    private void initializeCryptoContext(EncryptMode encryptMode, PaddingMode paddingMode) {
        if (config == null) {
            log.error("Failed to initialize crypto context, because config is null");
            throw new RuntimeException();
        }
        this.cryptoContext = new CryptoContext(this.config, encryptMode, paddingMode);
    }

    private String convertToPrettyMessage(String message, String username, Long createdAt) {
        String date = Instant.ofEpochMilli(createdAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));

        return String.format("[%s] %s: %s", date, username, message);
    }

    private record PendingMessage(long createdAt, String text) {}
}
