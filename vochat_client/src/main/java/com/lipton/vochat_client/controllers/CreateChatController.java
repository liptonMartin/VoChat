package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.dto.UserDto;
import com.lipton.vochat_client.handles.ChatHandle;
import com.lipton.vochat_client.handles.UserHandle;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.util.StringConverter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class CreateChatController {
    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final UserHandle userHandle;

    public CreateChatController(Application application) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.chatHandle = new ChatHandle(this.client, application.getConnection());
        this.userHandle = new UserHandle(this.client);
    }

    @FXML
    private Button backButton;

    @FXML
    private Label createRoomLabel;

    @FXML
    private ComboBox<UserDto> usersComboBox;

    @FXML
    private Button createRoom;

    @FXML
    private Label errorLabel;

    @FXML
    private void initialize() {
        createRoom.disableProperty().bind(
                usersComboBox.valueProperty().isNull()
        );

        usersComboBox.setConverter(new StringConverter<UserDto>() {
            @Override
            public String toString(UserDto user) {
                return user.username() + "(" + user.name() + " " + user.surname() + ")";
            }

            @Override
            public UserDto fromString(String string) {
                return null;
            }
        });

        userHandle.getUsers(application.getToken())
                .thenAccept(
                        users -> Platform.runLater(() ->
                                usersComboBox.getItems().setAll(users)
                        ))
                .exceptionally(error -> {
                    Platform.runLater(() -> {
                        log.error("Failed to fetch users: {}", error.getMessage());
                        errorLabel.setText("Error: " + error.getMessage());
                    });
                    return null;
                });

        backButton.setOnAction(_ -> back());
        createRoom.setOnAction(_ -> create());
    }

    @FXML
    private void create() {
        var partner = usersComboBox.getValue();
        var partnerId = partner.userId();

        try {
            chatHandle.createRoom(application.getToken(), partnerId);
        } catch (JsonProcessingException e) {
            errorLabel.setText(String.format("Error while creating room: %s", e.getMessage()));
        }
    }

    @FXML
    private void back() {
        var view = application.loadHomeView();
        application.refreshPage(view);
    }
}
