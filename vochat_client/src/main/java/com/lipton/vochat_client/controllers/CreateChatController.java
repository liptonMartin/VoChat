package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.dto.ContactDto;
import com.lipton.vochat_client.handles.ChatHandle;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.util.StringConverter;
import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Slf4j
public class CreateChatController {
    private final Application application;
    private final VoChatClient client;
    private final ChatHandle chatHandle;
    private final SimpleBooleanProperty creating = new SimpleBooleanProperty();

    public CreateChatController(Application application) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.chatHandle = new ChatHandle(this.client, application.getConnection());
    }

    @FXML
    private Button backButton;

    @FXML
    private ComboBox<ContactDto> contactsComboBox;

    @FXML
    private Button contactsButton;

    @FXML
    private Button createRoom;

    @FXML
    private Label errorLabel;

    @FXML
    private void initialize() {
        createRoom.disableProperty().bind(
                contactsComboBox.valueProperty().isNull().or(creating)
        );
        backButton.disableProperty().bind(creating);
        contactsButton.disableProperty().bind(creating);
        contactsComboBox.disableProperty().bind(creating);

        var userId = application.getUserId();
        contactsComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ContactDto contact) {
                return contact == null ? "" : "@" + contact.peerUsername(userId);
            }

            @Override
            public ContactDto fromString(String string) {
                return null;
            }
        });

        errorLabel.setText("Загрузка контактов…");
        client.getContactsAsync(application.getToken()).whenComplete((contacts, error) -> Platform.runLater(() -> {
            if (error != null) {
                log.warn("Failed to load contacts for a new chat", error);
                errorLabel.setText("Не удалось загрузить контакты.");
                return;
            }
            var acceptedContacts = contacts.stream()
                    .filter(contact -> contact.status() == ContactDto.Status.ACCEPTED)
                    .sorted(Comparator.comparing(contact -> contact.peerUsername(userId), String.CASE_INSENSITIVE_ORDER))
                    .toList();
            contactsComboBox.getItems().setAll(acceptedContacts);
            errorLabel.setText(acceptedContacts.isEmpty() ? "Принятых контактов пока нет." : "");
        }));

        backButton.setOnAction(_ -> back());
        createRoom.setOnAction(_ -> create());
    }

    @FXML
    private void create() {
        var partner = contactsComboBox.getValue();
        var partnerId = partner.peerId(application.getUserId());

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
    private void openContacts() {
        application.refreshPage(application.loadContactsView(application::loadCreateRoomView));
    }

    @FXML
    private void back() {
        var view = application.loadHomeView();
        application.refreshPage(view);
    }
}
