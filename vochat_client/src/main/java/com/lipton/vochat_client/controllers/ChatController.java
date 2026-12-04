package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
import com.lipton.vochat_client.handles.ChatHandle;
import com.lipton.vochat_client.models.ChatMessage;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import lombok.extern.slf4j.Slf4j;

import javax.naming.OperationNotSupportedException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

@Slf4j
public class ChatController {
    private final Application application;
    private final VoChatClient client;
    private final WsVoChatClient wsClient;
    private final ChatHandle chatHandle;
    private final UUID roomId;

    public ChatController(Application application, ChatHandle chatHandle, UUID roomId) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.wsClient = application.getWsVoChatClient();
        this.chatHandle = chatHandle;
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
                        }

                        var messages = chatMessages.stream().map(ChatMessage::toString).toList();
                        chatArea.setText(String.join("\n", messages));
                    });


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
                .sendMessage(token, message, roomId)
                .whenComplete((chatMessage, error) -> {
                    if (error != null) {
                        chatInfoLabel.setText("Пришел ответ от сервера: " + error.getMessage());
                    }

                    var chatMessageString = chatArea.getText().isEmpty() ? "" : "\n" + chatMessage.toString();
                    chatArea.appendText(chatMessageString);
                });
    }

}
