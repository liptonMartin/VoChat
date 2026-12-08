package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.dto.RoomDto;
import com.lipton.vochat_client.handles.WsHandle;
import com.lipton.vochat_client.payloads.NewRoomPayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

@Slf4j
public class HomeController {
    private final ObjectMapper mapper = new ObjectMapper();
    private final Application application;
    private final VoChatClient client;

    private final String WS_KEY = "home_controller_key";

    public HomeController(Application application) {
        this.application = application;
        this.client = application.getVoChatClient();
    }

    @FXML
    private Label chatLabel;

    @FXML
    private Label errorLabel;

    @FXML
    private ListView<UUID> chatList;

    @FXML
    private ListView<UUID> newChatList;

    @FXML
    private Button createRoom;

    @FXML
    private void initialize() {
        chatList.setOnMouseClicked(_ -> {
            UUID roomId = chatList.getSelectionModel().getSelectedItem();
            openChat(roomId);
        });

        newChatList.setOnMouseClicked(_ -> {
            UUID roomId = newChatList.getSelectionModel().getSelectedItem();
            openChat(roomId);
        });


        fetchRooms();

        createRoom.setOnAction(_ -> createRoom());

        connect();
    }

    private void openChat(UUID roomId) {
        if (roomId != null) {
            var view = application.loadChatView(roomId);
            application.unsubscribeToWs(WS_KEY);
            application.refreshPage(view);
        }
    }

    @FXML
    private void fetchRooms() {
        var token = application.getToken();

        client
                .fetchNewRooms(token)
                .whenComplete((response, error) -> {
                    Platform.runLater(() -> {
                        if (error != null) {
                            errorLabel.setText("Пришел ответ от сервера: ошибка: " + error.getMessage());
                            return;
                        }

                        var list = FXCollections.observableArrayList(response.stream().map(RoomDto::roomId).toList());
                        newChatList.setItems(list);
                    });
                });

        client
                .fetchAcceptedRooms(token)
                .whenComplete((response, error) -> {
                    Platform.runLater(() -> {
                        if (error != null) {
                            errorLabel.setText("Пришел ответ от сервера: ошибка: " + error.getMessage());
                            return;
                        }

                        var list = FXCollections.observableArrayList(response.stream().map(RoomDto::roomId).toList());
                        chatList.setItems(list);
                    });
                });

    }

    @FXML
    private void connect() {
        application.subscribeToWs(WS_KEY, message ->
                Platform.runLater(() -> {
                            try {
                                var wsMessage = mapper.readValue(message, WsMessage.class);
                                if (wsMessage.payload() instanceof NewRoomPayload payload) {
                                    log.info("ws[{}]: starting handle NewRoomPayload", WS_KEY);
                                    newChatList.getItems().add(payload.roomId());
                                } else {
                                    log.info("ws[{}}]: skip handle {}", WS_KEY, wsMessage.payload().getClass());
                                }
                            } catch (JsonProcessingException e) {
                                chatLabel.setText("Internal server error: " + e.getMessage());
                            }
                        }
                )
        );
    }

    @FXML
    private void createRoom() {
        var view = this.application.loadCreateRoomView();
        application.unsubscribeToWs(WS_KEY);
        this.application.refreshPage(view);
    }
}
