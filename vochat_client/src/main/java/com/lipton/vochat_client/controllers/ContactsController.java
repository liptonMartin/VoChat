package com.lipton.vochat_client.controllers;

import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.dto.ContactDto;
import com.lipton.vochat_client.dto.UserDto;
import com.lipton.vochat_client.views.FxmlView;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Slf4j
public class ContactsController {
    private final Application application;
    private final VoChatClient client;
    private final UUID userId;
    private final String token;
    private final Supplier<FxmlView> previousView;
    private final SimpleBooleanProperty busy = new SimpleBooleanProperty();
    private final SimpleBooleanProperty listReady = new SimpleBooleanProperty();
    private List<ContactDto> contacts = List.of();

    @FXML private ListView<ContactDto> acceptedList;
    @FXML private ListView<ContactDto> incomingList;
    @FXML private ListView<ContactDto> outgoingList;
    @FXML private Button backButton;
    @FXML private Button refreshButton;
    @FXML private Button addButton;
    @FXML private Button deleteButton;
    @FXML private Button acceptButton;
    @FXML private Button declineButton;
    @FXML private Label statusLabel;

    public ContactsController(Application application, Supplier<FxmlView> previousView) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.userId = application.getUserId();
        this.token = application.getToken();
        this.previousView = previousView;
    }

    @FXML
    private void initialize() {
        configureList(acceptedList, "Принятых контактов пока нет", "");
        configureList(incomingList, "Входящих приглашений пока нет", "");
        configureList(outgoingList, "Исходящих приглашений пока нет", " · ожидает ответа");

        var actionsUnavailable = busy.or(listReady.not());
        backButton.disableProperty().bind(busy);
        refreshButton.disableProperty().bind(busy);
        addButton.disableProperty().bind(actionsUnavailable);
        deleteButton.disableProperty().bind(actionsUnavailable.or(
                acceptedList.getSelectionModel().selectedItemProperty().isNull()));
        var incomingActionUnavailable = actionsUnavailable.or(
                incomingList.getSelectionModel().selectedItemProperty().isNull());
        acceptButton.disableProperty().bind(incomingActionUnavailable);
        declineButton.disableProperty().bind(incomingActionUnavailable);
        refresh();
    }

    private void configureList(ListView<ContactDto> list, String placeholder, String suffix) {
        list.setPlaceholder(new Label(placeholder));
        list.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(ContactDto contact, boolean empty) {
                super.updateItem(contact, empty);
                setText(empty || contact == null ? null : "@" + contact.peerUsername(userId) + suffix);
            }
        });
    }

    @FXML
    private void refresh() {
        refreshContacts("");
    }

    private void refreshContacts(String actionMessage) {
        busy.set(true);
        listReady.set(false);
        statusLabel.setText("Загрузка контактов…");
        client.getContactsAsync(token).whenComplete((loadedContacts, error) -> Platform.runLater(() -> {
            if (error == null) {
                showContacts(loadedContacts);
                listReady.set(true);
                statusLabel.setText(actionMessage);
            } else {
                log.warn("Failed to load contacts", error);
                var refreshError = "Не удалось обновить контакты. Нажмите «Обновить», чтобы повторить.";
                statusLabel.setText(actionMessage.isEmpty() ? refreshError : actionMessage + " " + refreshError);
            }
            busy.set(false);
        }));
    }

    private void showContacts(List<ContactDto> loadedContacts) {
        contacts = loadedContacts.stream()
                .sorted(Comparator.comparing(contact -> contact.peerUsername(userId), String.CASE_INSENSITIVE_ORDER))
                .toList();
        acceptedList.getItems().clear();
        incomingList.getItems().clear();
        outgoingList.getItems().clear();
        for (var contact : contacts) {
            if (contact.status() == ContactDto.Status.ACCEPTED) {
                acceptedList.getItems().add(contact);
            } else if (userId.equals(contact.inviteeId())) {
                incomingList.getItems().add(contact);
            } else {
                outgoingList.getItems().add(contact);
            }
        }
    }

    @FXML
    private void addContact() {
        busy.set(true);
        statusLabel.setText("Загрузка пользователей…");
        client.getUsersAsync(token).whenComplete((users, error) -> Platform.runLater(() -> {
            if (error != null) {
                log.warn("Failed to load users for a contact invitation", error);
                statusLabel.setText("Не удалось загрузить пользователей. Попробуйте ещё раз.");
                busy.set(false);
                return;
            }
            chooseInvitee(users);
        }));
    }

    private void chooseInvitee(List<UserDto> users) {
        var existingPeers = contacts.stream().map(contact -> contact.peerId(userId)).collect(Collectors.toSet());
        var candidates = users.stream()
                .filter(user -> !userId.equals(user.userId()) && !existingPeers.contains(user.userId()))
                .sorted(Comparator.comparing(UserDto::username, String.CASE_INSENSITIVE_ORDER))
                .map(Invitee::new)
                .toList();
        if (candidates.isEmpty()) {
            statusLabel.setText("Нет пользователей, которым можно отправить приглашение.");
            busy.set(false);
            return;
        }

        statusLabel.setText("");
        var dialog = new ChoiceDialog<Invitee>(null, candidates);
        dialog.initOwner(addButton.getScene().getWindow());
        dialog.setTitle("Добавить контакт");
        dialog.setHeaderText("Выберите, кому отправить приглашение в контакты");
        dialog.setContentText("Пользователь");
        var choice = dialog.showAndWait();
        if (choice.isPresent()) {
            var user = choice.get().user();
            updateContacts(client.inviteContactAsync(token, user.userId()),
                    "Приглашение отправлено @" + user.username() + ".",
                    "Не удалось отправить приглашение.");
        } else {
            busy.set(false);
        }
    }

    @FXML
    private void acceptInvitation() {
        var contact = incomingList.getSelectionModel().getSelectedItem();
        updateContacts(client.acceptContactAsync(token, contact.inviterId()),
                "Приглашение принято.", "Не удалось принять приглашение.");
    }

    @FXML
    private void declineInvitation() {
        var contact = incomingList.getSelectionModel().getSelectedItem();
        updateContacts(client.declineContactAsync(token, contact.inviterId()),
                "Приглашение отклонено.", "Не удалось отклонить приглашение.");
    }

    @FXML
    private void deleteContact() {
        var contact = acceptedList.getSelectionModel().getSelectedItem();
        updateContacts(client.deleteContactAsync(token, contact.peerId(userId)),
                "Контакт удалён.", "Не удалось удалить контакт.");
    }

    private void updateContacts(CompletableFuture<Void> request, String successMessage, String failureMessage) {
        busy.set(true);
        statusLabel.setText("Выполняется запрос…");
        request.whenComplete((_, error) -> Platform.runLater(() -> {
            if (error != null) {
                log.warn(failureMessage, error);
            }
            refreshContacts(error == null ? successMessage : failureMessage);
        }));
    }

    @FXML
    private void back() {
        application.refreshPage(previousView.get());
    }

    private record Invitee(UserDto user) {
        @Override
        public String toString() {
            return "@" + user.username();
        }
    }
}
