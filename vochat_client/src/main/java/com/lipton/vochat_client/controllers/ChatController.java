package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.exceptions.PartnerNotAcceptRoom;
import com.lipton.vochat_client.handles.ChatHandle;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import javax.naming.OperationNotSupportedException;
import java.sql.SQLException;
import java.util.UUID;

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

        client
                .getRoomAsync(application.getToken(), roomId)
                .whenComplete((roomDto, error) -> {
                    Platform.runLater(() -> {
                        if (error != null) {
                            chatInfoLabel.setText("Пришел ответ от сервера: " + error.getMessage());
                            return;
                        }

                        var userId = application.getUserId();
                        try {
                            chatHandle.processOpenChat(userId, roomDto, application.getToken());
                        } catch (JsonProcessingException e) {
                            chatInfoLabel.setText("Ошибка при открытии комнаты: " + e.getMessage());
                            return;
                        } catch (SQLException e) {
                            chatInfoLabel.setText("Ошибка при обращении к локальной базе данных: " + e.getSQLState());
                            return;
                        } catch (OperationNotSupportedException e) {
                            chatInfoLabel.setText("Внутренняя ошибка: " + e.getMessage());
                            return;
                        } catch (PartnerNotAcceptRoom e) {
                            chatInfoLabel.setText("Собеседник еще не принял приглашение на открытие чата");
                            return;
                        }
                    });


                });

        sendMessageButton.setOnAction(_ -> sendMessage());
    }

    @FXML
    private void sendMessage() {

    }


}
