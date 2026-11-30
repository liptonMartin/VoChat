package com.lipton.vochat_client.controllers;

import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.WsVoChatClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

public class HomeController {
    private final Application application;
    private final WsVoChatClient client;

    public HomeController(Application application) {
        this.application = application;
        this.client = application.getWsVoChatClient();
    }

    @FXML
    private Label chatLabel;

    @FXML
    private ListView<String> chatList;

    @FXML
    private Button createRoom;

    @FXML
    private void initialize() {
        createRoom.setOnAction(_ -> createRoom());

        connect();
    }

    @FXML
    private void connect() {
        var token = application.getToken();

        client.connect(token, message -> {
            Platform.runLater(() -> {
                chatList.getItems().add(message);
            });
        });
    }

    @FXML
    private void createRoom() {
        var view = this.application.loadCreateRoomView();
        this.application.refreshPage(view);
    }

}
