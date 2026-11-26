package com.lipton.vochat_client.controllers;

import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.WsVoChatClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

public class HomeController {
    private final Application application;
    private final WsVoChatClient client;

    public HomeController(Application application) {
        this.application = application;
        this.client = application.getWsVoChatClient();
    }

    @FXML
    private Label label;

    @FXML
    private Button button;

    @FXML
    private void initialize() {
        button.setOnAction(_ -> connect());
    }

    @FXML
    private void connect() {
        var token = application.getToken();

        client.connect(token, message -> {
            Platform.runLater(() -> {
                label.setText(message);
            });
        });
    }

}
