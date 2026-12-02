package com.lipton.vochat_client.controllers;

import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.models.RoomInfo;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

public class ChatController {
    private final Application application;
    private final VoChatClient client;
    private final WsVoChatClient wsClient;
    private final RoomInfo room;

    public ChatController(Application application, RoomInfo room) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.wsClient = application.getWsVoChatClient();
        this.room = room;
    }

    @FXML
    private Label chatLabel;

    @FXML
    private TextArea chatArea;

    @FXML
    private TextField messageField;

    @FXML
    private Button sendMessageButton;

    @FXML
    private void initialize() {
        chatLabel.setText("Room " + this.room.roomId().toString());

        sendMessageButton.setOnAction(_ -> sendMessage());
    }

    @FXML
    private void sendMessage() {

    }


}
