package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.dto.RoomDto;
import com.lipton.vochat_client.payloads.AcceptRoomPayload;
import com.lipton.vochat_client.payloads.DeleteRoomPayload;
import com.lipton.vochat_client.payloads.NewRoomPayload;
import com.lipton.vochat_client.payloads.UserOfflinePayload;
import com.lipton.vochat_client.payloads.UserOnlinePayload;
import com.lipton.vochat_client.payloads.WsMessage;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Slf4j
public class HomeController {
    private static final String WS_KEY = "home_controller_key";

    private final ObjectMapper mapper = new ObjectMapper();
    private final Application application;
    private final VoChatClient client;
    private final Map<UUID, String> usernames = new HashMap<>();
    private final Map<UUID, Boolean> peerPresence = new HashMap<>();
    private final Set<UUID> presenceEventsSinceRefresh = new HashSet<>();
    private final Map<UUID, RoomEntry> incomingInvitations = new HashMap<>();
    private final Set<UUID> deletedRooms = new HashSet<>();
    private final SimpleBooleanProperty deletingChat = new SimpleBooleanProperty();
    private boolean active = true;

    public HomeController(Application application) {
        this.application = application;
        this.client = application.getVoChatClient();
    }

    @FXML
    private Label accountLabel;

    @FXML
    private Label errorLabel;

    @FXML
    private ListView<RoomEntry> chatList;

    @FXML
    private ListView<RoomEntry> newChatList;

    @FXML
    private Button openChatButton;

    @FXML
    private Button deleteChatButton;

    @FXML
    private Button openInvitationButton;

    @FXML
    private Button refreshButton;

    @FXML
    private void initialize() {
        accountLabel.setText("Вы вошли как @" + application.getUsername());
        configureRoomList(chatList, openChatButton);
        deleteChatButton.disableProperty().bind(
                chatList.getSelectionModel().selectedItemProperty().isNull().or(deletingChat));
        configureRoomList(newChatList, openInvitationButton);
        chatList.setPlaceholder(new Label("Активных чатов пока нет"));
        newChatList.setPlaceholder(new Label("Приглашений пока нет"));
        application.subscribeToWs(WS_KEY, this::onWsMessage);
        fetchRooms();
    }

    private void configureRoomList(ListView<RoomEntry> list, Button openButton) {
        list.setCellFactory(_ -> new ListCell<>() {
            private final PresenceIndicator presence = new PresenceIndicator();

            @Override
            protected void updateItem(RoomEntry room, boolean empty) {
                super.updateItem(room, empty);
                if (empty || room == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                setText(roomLabel(room));
                presence.setOnline(peerPresence.get(room.peerId()));
                setContentDisplay(ContentDisplay.RIGHT);
                setGraphic(presence);
            }
        });
        openButton.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        openButton.setOnAction(_ -> openChat(list.getSelectionModel().getSelectedItem()));
        list.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                openChat(list.getSelectionModel().getSelectedItem());
            }
        });
        list.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                openChat(list.getSelectionModel().getSelectedItem());
                event.consume();
            }
        });
    }

    private String roomLabel(RoomEntry room) {
        var username = usernames.get(room.peerId());
        var label = username == null ? "Чат " + room.roomId().toString().substring(0, 8) : "@" + username;
        return room.outgoingInvitation() ? label + " · ожидает ответа" : label;
    }

    private void openChat(RoomEntry room) {
        if (room != null) {
            leaveHome();
            application.refreshPage(application.loadChatView(room.roomId(), usernames.get(room.peerId())));
        }
    }

    @FXML
    private void deleteChat() {
        var room = chatList.getSelectionModel().getSelectedItem();
        if (room == null || deletingChat.get()) {
            return;
        }
        deletingChat.set(true);
        errorLabel.setText("");
        client.deleteRoomAsync(application.getToken(), room.roomId()).whenComplete((_, error) -> Platform.runLater(() -> {
            if (!active) {
                return;
            }
            deletingChat.set(false);
            if (error == null) {
                removeRoom(room.roomId());
            } else if (!deletedRooms.contains(room.roomId())) {
                log.warn("Failed to delete room {}", room.roomId(), error);
                errorLabel.setText("Не удалось удалить чат.");
            }
        }));
    }

    @FXML
    private void fetchRooms() {
        presenceEventsSinceRefresh.clear();
        refreshButton.setDisable(true);
        errorLabel.setText("Загрузка чатов…");
        var token = application.getToken();
        var usersRequest = client.getUsersAsync(token).whenComplete((users, error) -> Platform.runLater(() -> {
            if (!active || error != null) {
                if (error != null) {
                    log.warn("Failed to load usernames", error);
                }
                return;
            }
            users.forEach(user -> usernames.put(user.userId(), user.username()));
            chatList.refresh();
            newChatList.refresh();
        }));
        var invitations = loadRooms(newChatList, client.fetchNewRooms(token), true);
        var chats = loadRooms(chatList, client.fetchAcceptedRooms(token), false);
        CompletableFuture.allOf(chats, invitations, usersRequest).whenComplete((_, error) -> Platform.runLater(() -> {
            if (active) {
                refreshButton.setDisable(false);
                errorLabel.setText(error == null ? "" : "Не удалось обновить все данные. Попробуйте ещё раз.");
            }
        }));
    }

    private CompletableFuture<List<RoomDto>> loadRooms(
            ListView<RoomEntry> target, CompletableFuture<List<RoomDto>> request, boolean pending
    ) {
        return request.whenComplete((rooms, error) -> Platform.runLater(() -> {
            if (!active || error != null) {
                return;
            }
            var userId = application.getUserId();
            var entries = rooms.stream().filter(room -> !deletedRooms.contains(room.roomId())).map(room -> {
                UUID peerId = room.peerId(userId);
                if (!presenceEventsSinceRefresh.contains(peerId)) {
                    peerPresence.put(peerId, room.peerOnline(userId));
                }
                return new RoomEntry(room.roomId(), peerId, pending && userId.equals(room.creatorId()));
            }).toList();
            target.getItems().setAll(entries);
            if (pending) {
                incomingInvitations.values().forEach(this::addInvitation);
            } else {
                entries.forEach(room -> incomingInvitations.remove(room.roomId()));
                newChatList.getItems().removeIf(room -> entries.stream()
                        .anyMatch(chat -> chat.roomId().equals(room.roomId())));
            }
            chatList.refresh();
            newChatList.refresh();
        }));
    }

    private void onWsMessage(String message) {
        Platform.runLater(() -> {
            if (!active) {
                return;
            }
            try {
                var wsMessage = mapper.readValue(message, WsMessage.class);
                if (wsMessage.payload() instanceof NewRoomPayload payload
                        && !application.getUserId().equals(payload.creatorId())) {
                    var invitation = new RoomEntry(payload.roomId(), payload.creatorId(), false);
                    incomingInvitations.put(invitation.roomId(), invitation);
                    addInvitation(invitation);
                } else if (wsMessage.payload() instanceof DeleteRoomPayload payload) {
                    removeRoom(payload.roomId());
                } else if (wsMessage.payload() instanceof AcceptRoomPayload) {
                    fetchRooms();
                } else if (wsMessage.payload() instanceof UserOfflinePayload payload) {
                    updatePeerPresence(payload.userId(), false);
                } else if (wsMessage.payload() instanceof UserOnlinePayload payload) {
                    updatePeerPresence(payload.userId(), true);
                }
            } catch (JsonProcessingException e) {
                log.warn("Failed to read WebSocket event on home screen", e);
            }
        });
    }

    private void removeRoom(UUID roomId) {
        deletedRooms.add(roomId);
        incomingInvitations.remove(roomId);
        chatList.getItems().removeIf(room -> room.roomId().equals(roomId));
        newChatList.getItems().removeIf(room -> room.roomId().equals(roomId));
    }

    private void updatePeerPresence(UUID peerId, boolean online) {
        presenceEventsSinceRefresh.add(peerId);
        peerPresence.put(peerId, online);
        chatList.refresh();
        newChatList.refresh();
    }

    private void addInvitation(RoomEntry invitation) {
        if (chatList.getItems().stream().noneMatch(room -> room.roomId().equals(invitation.roomId()))
                && newChatList.getItems().stream().noneMatch(room -> room.roomId().equals(invitation.roomId()))) {
            newChatList.getItems().add(invitation);
        }
    }

    @FXML
    private void createRoom() {
        leaveHome();
        application.refreshPage(application.loadCreateRoomView());
    }

    @FXML
    private void openContacts() {
        leaveHome();
        application.refreshPage(application.loadContactsView(application::loadHomeView));
    }

    @FXML
    private void logout() {
        leaveHome();
        application.logout();
    }

    private void leaveHome() {
        active = false;
        application.unsubscribeToWs(WS_KEY);
    }

    private record RoomEntry(UUID roomId, UUID peerId, boolean outgoingInvitation) {}
}
