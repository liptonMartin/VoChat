package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.crypto.configs.Rc6Config;
import com.lipton.vochat_client.crypto.context.CryptoContext;
import com.lipton.vochat_client.crypto.models.EncryptMode;
import com.lipton.vochat_client.crypto.models.PaddingMode;
import com.lipton.vochat_client.database.Repository;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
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
import java.util.UUID;

@Slf4j
public class ChatController {
    private final ObjectMapper mapper = new ObjectMapper();
    private Rc6Config config;
    private CryptoContext cryptoContext;

    private final Application application;
    private final VoChatClient client;
    private final WsVoChatClient wsClient;
    private final ChatHandle chatHandle;
    private final Repository repository;
    private final UUID roomId;

    public ChatController(Application application, ChatHandle chatHandle, UUID roomId) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.wsClient = application.getWsVoChatClient();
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

        var userId = application.getUserId();
        var jwtToken = application.getToken();

        client
                .getRoomAsync(application.getToken(), roomId)
                .thenComposeAsync(roomDto -> chatHandle.processOpenChat(userId, roomDto, jwtToken))
                .thenComposeAsync(_ -> chatHandle.loadChat(roomId))
                .whenComplete((chatMessages, error) -> {
                    Platform.runLater(() -> {
                        if (error != null) {
                            chatInfoLabel.setText("Пришел ответ от сервера: " + error.getMessage());
                            return;
                        }

                        var messages = chatMessages.stream().map(ChatMessage::toString).toList();
                        chatArea.setText(String.join("\n", messages));
                    });
                });

        try {
            var key = repository.getKey(roomId);
            // TODO: нужно это сделать на уровне создания комнаты
            this.config = new Rc6Config(key.getBytes(StandardCharsets.UTF_8));
            this.cryptoContext = new CryptoContext(config, EncryptMode.ECB, PaddingMode.ANSI_X923, new byte[32]);
        } catch (SQLException e) {
            Platform.runLater(() -> {
                chatInfoLabel.setText("Ключ еще не создан. Нужно обменятся ключами с другим пользователем");
            });
        }


        application.subscribeToWs(roomId.toString(), message -> {
                    try {
                        var wsMessage = mapper.readValue(message, WsMessage.class);
                        if (wsMessage.payload() instanceof MessagePayload payload) {
                            var chatMessageDto = payload.toChatMessageDto(roomId); // FIXME: room_id должен передаваться, иначе непонятно в какой именно чат было отправлено сообщение
                            chatHandle.saveMessageLocal(roomId, chatMessageDto).thenApply(chatMessage -> {
                                        Platform.runLater(() -> {
                                            chatArea.appendText(chatMessage.toString());
                                        });
                                        return null;
                                    }
                            );
                        }
                        if (wsMessage.payload() instanceof AcceptRoomPayload(
                                UUID id, String partnerNumber, String mod1
                        )) {
                            if (id != roomId) {
                                log.info("ws[{}}]: skip accept room payload, because other room {}", roomId, id);
                                return;
                            }

                            var powPartnerNumber = new BigInteger(partnerNumber);
                            var mod = new BigInteger(mod1);
                            try {
                                chatHandle.processPartnerAcceptRoom(roomId, powPartnerNumber, mod);
                            } catch (SQLException | OperationNotSupportedException e) {
                                log.error("Failed to process partner accept room: {}", e.getMessage());
                            }

                        } else {
                            log.info("ws[{}}]: skip handle {}", roomId, wsMessage.payload().getClass());
                        }
                    } catch (JsonProcessingException e) {
                        chatInfoLabel.setText("Internal server error: " + e.getMessage());
                        log.error("Failed to parse server ws response: {}", e.getMessage());
                    }
                }
        );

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

}
