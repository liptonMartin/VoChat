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
import com.lipton.vochat_client.handles.ChatHandle;
import com.lipton.vochat_client.models.ChatMessage;
import com.lipton.vochat_client.payloads.AcceptRoomPayload;
import com.lipton.vochat_client.payloads.MessagePayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Slf4j
public class ChatController {
    private final ObjectMapper mapper = new ObjectMapper();
    private Rc6Config config;
    private CryptoContext cryptoContext;

    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final Repository repository;
    private final UUID roomId;

    public ChatController(Application application, ChatHandle chatHandle, UUID roomId) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.chatHandle = chatHandle;
        this.repository = new Repository(this.application.getConnection());
        this.roomId = roomId;
    }

    @FXML
    private Label chatLabel;

    @FXML
    private Label chatInfoLabel;

    @FXML
    private TextArea chatArea;

    @FXML
    private TextField messageField;

    @FXML
    private Button sendMessageButton;

    @FXML
    private void initialize() {
        chatLabel.setText("Room " + roomId.toString());

        processOpenChat()
                .thenRunAsync(this::loadLocalKey)
                .thenRunAsync(this::subscribeToWs)
                .exceptionally((error) -> {
                    Platform.runLater(() ->
                            chatInfoLabel.setText("Internal error from server: " + error.getMessage())
                    );
                    return null;
                });

        sendMessageButton.setOnAction(_ -> sendMessage());
    }

    @FXML
    private void sendMessage() {
        var message = messageField.getText();
        if (message.isEmpty())
            return;

        var token = application.getToken();
        chatHandle
                .encryptMessageAsync(cryptoContext, message)
                .thenCompose(encrypted -> chatHandle.sendMessage(token, encrypted, roomId))
                .whenComplete((_, error) -> {
                    Platform.runLater(() -> {
                        if (error != null) {
                            chatInfoLabel.setText("Пришел ответ от сервера: " + error.getMessage());
                            return;
                        }

                        messageField.clear();
                    });

                });
    }

    private CompletableFuture<Void> processOpenChat() {
        var userId = application.getUserId();
        var jwtToken = application.getToken();

        return client
                .getRoomAsync(application.getToken(), roomId)
                .thenComposeAsync(roomDto -> chatHandle.processOpenChat(userId, roomDto, jwtToken))
                .thenComposeAsync(_ -> chatHandle.loadChat(roomId))
                .thenAcceptAsync((chatMessages) -> {
                    Platform.runLater(() -> {
                        var messages = chatMessages.stream().map(ChatMessage::toString).toList();
                        chatArea.setText(String.join("\n", messages));
                    });
                });
    }

    private void loadLocalKey() {
        try {
            var key = repository.getKey(roomId);

            if (key == null) {
                chatInfoLabel.setText("Пользователи еще не обменялись ключами");
            } else {
                // TODO: нужно сделать выбор алгоритма на уровне создания комнаты
                // TODO: использоваь значения из комнаты, а не хардкод
                initializeConfig(Algorithm.RC6, key);
                initializeCryptoContext(EncryptMode.ECB, PaddingMode.ANSI_X923);
            }
        } catch (SQLException e) {
            Platform.runLater(() -> {
                chatInfoLabel.setText("Ошибка в локальной базе данных");
                throw new RuntimeException(e);
            });
        }
    }

    private void subscribeToWs() {
        application.subscribeToWs(roomId.toString(), message -> {
            try {
                var wsMessage = mapper.readValue(message, WsMessage.class);
                if (wsMessage.payload() instanceof MessagePayload payload) {
                    var chatMessageDto = payload.toChatMessageDto(roomId); // FIXME: room_id должен передаваться, иначе непонятно в какой именно чат было отправлено сообщение

                    var cipherText = chatMessageDto.message();
                    var direction = Objects.equals(payload.senderId(), application.getUserId()) ? "outgoing" : "incoming";
                    var context = cryptoContext;
                    log.info("ws[{}]: received {} MESSAGE, createdAt={}, cryptoReady={}",
                            roomId, direction, payload.createdAt(), context != null);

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
                        chatHandle.saveDecryptedMessageLocal(roomId, decryptedMessage, chatMessageDto.senderUsername(), chatMessageDto.createdAt());

                        Platform.runLater(() -> {
                            var messages = chatArea.getText();
                            var newMessage = convertToPrettyMessage(decryptedMessage, chatMessageDto.senderUsername(), chatMessageDto.createdAt());
                            var newPrettyMessage = (messages.isEmpty() ? "" : "\n") + newMessage;
                            chatArea.appendText(newPrettyMessage);
                            log.info("ws[{}]: displayed {} MESSAGE, createdAt={}",
                                    roomId, direction, payload.createdAt());
                        });
                    });
                } else if (wsMessage.payload() instanceof AcceptRoomPayload(
                        UUID id, String powPartnerNumber, String mod
                )) {
                    processAcceptRoomPayload(id, powPartnerNumber, mod);
                } else {
                    log.info("ws[{}]: skip handle {}", roomId, wsMessage.payload().getClass());
                }
            } catch (JsonProcessingException e) {
                log.error("Failed to parse server ws response: {}", e.getMessage());
                Platform.runLater(() -> chatInfoLabel.setText("Internal server error: " + e.getMessage()));
            }
        });
    }

    private void processAcceptRoomPayload(UUID id, String powPartnerNumberString, String modString) {
        if (!roomId.equals(id)) {
            log.info("ws[{}}]: skip accept room payload, because other room {}", roomId, id);
            return;
        }

        var powPartnerNumber = new BigInteger(powPartnerNumberString);
        var mod = new BigInteger(modString);
        try {
            var key = chatHandle.processPartnerAcceptRoom(roomId, powPartnerNumber, mod);
            // TODO: использоваь значения из комнаты, а не хардкод
            initializeConfig(Algorithm.RC6, key);
            initializeCryptoContext(EncryptMode.ECB, PaddingMode.ANSI_X923);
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
}
