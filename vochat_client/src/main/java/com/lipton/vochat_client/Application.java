package com.lipton.vochat_client;

import com.lipton.vochat_client.clients.VoChatClient;
import com.lipton.vochat_client.configs.ApplicationState;
import com.lipton.vochat_client.controllers.AuthController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class Application extends javafx.application.Application {
    private final ApplicationState state = new ApplicationState();
    private Scene scene;

    private VoChatClient client = new VoChatClient();

    private AuthController authController = new AuthController(this.client);

    @Override
    public void start(Stage stage) throws IOException {
        var fxmlLoader = loadCurrentView();
        this.scene = new Scene(fxmlLoader.load());
        stage.setTitle("Hello!");
        stage.setScene(scene);
        stage.show();
    }

    public void refreshPage() throws IOException {
        var fxmlLoader = loadCurrentView();
        this.scene.setRoot(fxmlLoader.load());
    }

    private FXMLLoader loadCurrentView() {
        if (!state.isAuthenticated())
            return loadRegisterView();
        return LoadHomeView();
    }

    private FXMLLoader loadRegisterView() {
        var loader = new FXMLLoader(Application.class.getResource("register-view.fxml"));
        loader.setController(authController);
        return loader;
    }

    private FXMLLoader LoadLoginView() {
        return new FXMLLoader(Application.class.getResource("login-view.fxml"));
    }

    private FXMLLoader LoadHomeView() {
        return new FXMLLoader(Application.class.getResource("home-view.fxml"));
    }
}
