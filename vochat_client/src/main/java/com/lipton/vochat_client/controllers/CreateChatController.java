package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.dto.UserDto;
import com.lipton.vochat_client.handles.ChatHandle;
import com.lipton.vochat_client.handles.UserHandle;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.util.StringConverter;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Slf4j
public class CreateChatController {
    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final UserHandle userHandle;
    private final SimpleBooleanProperty creating = new SimpleBooleanProperty();

    public CreateChatController(Application application) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.chatHandle = new ChatHandle(this.client, application.getConnection());
        this.userHandle = new UserHandle(this.client);
    }

    @FXML
    private Button backButton;

    @FXML
    private ComboBox<UserDto> usersComboBox;

    @FXML
    private Button createRoom;

    @FXML
    private Label errorLabel;

    @FXML
    private void initialize() {
        createRoom.disableProperty().bind(
                usersComboBox.valueProperty().isNull().or(creating)
        );
        backButton.disableProperty().bind(creating);
        usersComboBox.disableProperty().bind(creating);

        usersComboBox.setConverter(new StringConverter<UserDto>() {
            @Override
            public String toString(UserDto user) {
                return user == null ? "" : "@" + user.username();
            }

            @Override
            public UserDto fromString(String string) {
                return null;
            }
        });

        var userId = application.getUserId();
        errorLabel.setText("Загрузка пользователей…");
        userHandle.getUsers(application.getToken())
                .thenAccept(
                        users -> Platform.runLater(() -> {
                            var contacts = users.stream().filter(user -> !userId.equals(user.userId())).toList();
                            usersComboBox.getItems().setAll(contacts);
                            errorLabel.setText(contacts.isEmpty() ? "Других пользователей пока нет" : "");
                        }))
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

        creating.set(true);
        errorLabel.setText("Отправка приглашения…");
        var token = application.getToken();
        CompletableFuture.supplyAsync(() -> {
            try {
                return chatHandle.createRoom(token, partnerId);
            } catch (JsonProcessingException e) {
                throw new CompletionException(e);
            }
        }).thenCompose(request -> request).whenComplete((_, error) -> Platform.runLater(() -> {
            if (error == null) {
                back();
            } else {
                creating.set(false);
                log.warn("Failed to create chat", error);
                errorLabel.setText("Не удалось создать чат. Попробуйте ещё раз.");
            }
        }));
    }

    @FXML
    private void back() {
        var view = application.loadHomeView();
        application.refreshPage(view);
    }
}
