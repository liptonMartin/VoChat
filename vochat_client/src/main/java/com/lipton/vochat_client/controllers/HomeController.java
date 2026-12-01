package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.payloads.NewRoomPayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

public class HomeController {
    private final ObjectMapper mapper = new ObjectMapper();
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
    private ListView<String> newChatList;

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

        client.connect(token, message ->
                Platform.runLater(() -> {
                    try {
                        var wsMessage = mapper.readValue(message, WsMessage.class);

                        switch (wsMessage.payload()) {
                            case NewRoomPayload newRoom -> newChatList.getItems().add(newRoom.creatorId().toString());
                            default -> chatLabel.setText("Internal server error (invalid payload from server)");
                        }
                    } catch (JsonProcessingException e) {
                        chatLabel.setText("Internal server error: " + e.getMessage());
                    }
                })
        );
    }

    @FXML
    private void createRoom() {
        var view = this.application.loadCreateRoomView();
        this.application.refreshPage(view);
    }

}
