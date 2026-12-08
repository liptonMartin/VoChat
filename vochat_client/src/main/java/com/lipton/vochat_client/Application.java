package com.lipton.vochat_client;

import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.clients.WsVoChatClient;
import com.lipton.vochat_client.configs.ApplicationState;
import com.lipton.vochat_client.controllers.*;
import com.lipton.vochat_client.database.DbEngine;
import com.lipton.vochat_client.handles.ChatHandle;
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

@Slf4j
public class Application extends javafx.application.Application {
    private final ApplicationState state = new ApplicationState();
    private Scene scene;
    private Stage stage;

    private VoChatClient client = new VoChatClient();
    private WsVoChatClient wsClient = new WsVoChatClient();

    private DbEngine engine;
    private final WsHandle wsHandle = new WsHandle(this.wsClient);

    private RegisterController registerController = new RegisterController(this);
    private LoginController loginController = new LoginController(this);
    private HomeController homeContoller = new HomeController(this);
    private CreateChatController createChatController = new CreateChatController(this);

    @Override
    public void start(Stage stage) throws IOException {
        var view = loadCurrentView();
        this.scene = new Scene(view.loader().load());
        this.stage = stage;

        stage.setTitle(view.title());
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() throws SQLException {
        if (engine != null) {
            engine.close();
            engine = null;
        }
        if (wsClient != null) {
            wsClient.disconnect();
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
        loader.setController(registerController);
        return new FxmlView(loader, "register");
    }

    public FxmlView loadLoginView() {
        var loader = new FXMLLoader(Application.class.getResource("login-view.fxml"));
        loader.setController(loginController);
        return new FxmlView(loader, "login");
    }

    public FxmlView loadHomeView() {
        var loader = new FXMLLoader(Application.class.getResource("home-view.fxml"));
        loader.setController(homeContoller);
        return new FxmlView(loader, "home");
    }

    public FxmlView loadCreateRoomView() {
        var loader = new FXMLLoader(Application.class.getResource("create-room-view.fxml"));
        loader.setController(createChatController);
        return new FxmlView(loader, "create room");
    }

    public FxmlView loadChatView(UUID roomId) {
        var loader = new FXMLLoader(Application.class.getResource("chat.fxml"));

        var chatHandle = new ChatHandle(getVoChatClient(), getConnection());
        var controller = new ChatController(this, chatHandle, roomId);
        loader.setController(controller);
        return new FxmlView(loader, "Chat " + roomId);
    }

    private FxmlView loadCurrentView() {
        if (!state.isAuthenticated())
            return loadLoginView();
        return loadHomeView();
    }
}
