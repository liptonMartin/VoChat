package com.lipton.vochat_client;

import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.configs.ApplicationState;
import com.lipton.vochat_client.controllers.*;
import com.lipton.vochat_client.database.DbEngine;
import com.lipton.vochat_client.handles.ChatHandle;
import com.lipton.vochat_client.handles.MessageHandler;
import com.lipton.vochat_client.handles.WsHandle;
import com.lipton.vochat_client.views.FxmlView;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Slf4j
public class Application extends javafx.application.Application {
    private final ApplicationState state = new ApplicationState();
    private Scene scene;
    private Stage stage;

    private final VoChatClient client = new VoChatClient();
    private final WsVoChatClient wsClient = new WsVoChatClient();

    private DbEngine engine;
    private final WsHandle wsHandle = new WsHandle(this.wsClient);
    @Getter
    private MessageHandler messageHandler;

    @Override
    public void start(Stage stage) throws IOException {
        var view = loadCurrentView();
        this.scene = new Scene(view.loader().load());
        this.stage = stage;

        stage.setTitle(view.title());
        stage.setScene(scene);
        stage.setMinWidth(460);
        stage.setMinHeight(460);
        stage.show();
    }

    @Override
    public void stop() throws SQLException {
        wsHandle.stop();
        closeEngine();
    }

    public void logout() {
        scene.getRoot().setDisable(true);
        client.logoutAsync(getToken()).whenComplete((_, error) -> Platform.runLater(() -> {
            if (error != null) {
                log.warn("Failed to notify the server about logout", error);
            }
            finishLogout();
        }));
    }

    private void finishLogout() {
        wsHandle.stop();
        messageHandler = null;
        try {
            closeEngine();
        } catch (SQLException e) {
            log.error("Failed to close the local database on logout", e);
        } finally {
            state.clear();
            refreshPage();
        }
    }

    private void closeEngine() throws SQLException {
        if (engine != null) {
            var openEngine = engine;
            engine = null;
            openEngine.close();
        }
    }

    public void startEngine(UUID userId) {
        try {
            this.engine = new DbEngine(userId);
        } catch (IOException | SQLException e2) {
            log.error("Failed to start DB engine! Exit application!");
            Platform.exit();
        }
    }

    public Connection getConnection() {
        if (engine == null)
            startEngine(state.getUserId());

        try {
            return engine.getConnection();
        } catch (SQLException e) {
            log.error("Failed to get connection to sqlite");
            return null;
        }
    }

    public void startWs() {
        messageHandler = new MessageHandler(this, client, getConnection());
        messageHandler.start();
        wsHandle.start(getToken());
    }

    public void subscribeToWs(String key, Consumer<String> onMessage) {
        wsHandle.subscribe(key, onMessage);
    }

    public void unsubscribeToWs(String key) {
        wsHandle.unsubscribe(key);
    }

    public VoChatClient getVoChatClient() {
        return client;
    }

    public WsVoChatClient getWsVoChatClient() {
        return wsClient;
    }

    public String getToken() {
        return state.getJwtToken();
    }

    public void setToken(String token) {
        this.state.setJwtToken(token);
    }

    public UUID getUserId() {
        return state.getUserId();
    }

    public void setUserId(UUID userId) {
        this.state.setUserId(userId);
    }

    public String getUsername() {
        return state.getUsername();
    }

    public void setUsername(String username) {
        state.setUsername(username);
    }

    public void refreshPage() {
        var view = loadCurrentView();
        refreshPage(view);
    }

    public void refreshPage(FxmlView view) {
        try {
            this.scene.setRoot(view.loader().load());
            this.stage.setTitle(view.title());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public FxmlView loadRegisterView() {
        var loader = new FXMLLoader(Application.class.getResource("register-view.fxml"));
        loader.setController(new RegisterController(this));
        return new FxmlView(loader, "VoChat — Регистрация");
    }

    public FxmlView loadLoginView() {
        return loadLoginView(null);
    }

    public FxmlView loadLoginView(String registeredUsername) {
        var loader = new FXMLLoader(Application.class.getResource("login-view.fxml"));
        loader.setController(new LoginController(this, registeredUsername));
        return new FxmlView(loader, "VoChat — Вход");
    }

    public FxmlView loadHomeView() {
        var loader = new FXMLLoader(Application.class.getResource("home-view.fxml"));
        loader.setController(new HomeController(this));
        return new FxmlView(loader, "VoChat — Чаты");
    }

    public FxmlView loadContactsView(Supplier<FxmlView> previousView) {
        var loader = new FXMLLoader(Application.class.getResource("contacts-view.fxml"));
        loader.setController(new ContactsController(this, previousView));
        return new FxmlView(loader, "VoChat — Контакты");
    }

    public FxmlView loadCreateRoomView() {
        var loader = new FXMLLoader(Application.class.getResource("create-room-view.fxml"));
        var createChatController = new CreateChatController(this);
        loader.setController(createChatController);
        return new FxmlView(loader, "VoChat — Новый чат");
    }

    public FxmlView loadChatView(UUID roomId, String peerUsername) {
        var loader = new FXMLLoader(Application.class.getResource("chat.fxml"));

        var chatHandle = new ChatHandle(getVoChatClient(), getConnection());
        var controller = new ChatController(this, chatHandle, roomId, peerUsername);
        loader.setController(controller);
        return new FxmlView(loader, "VoChat — Переписка");
    }

    private FxmlView loadCurrentView() {
        if (!state.isAuthenticated())
            return loadLoginView();
        return loadHomeView();
    }
}
