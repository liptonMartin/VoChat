package com.lipton.vochat_client.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.lipton.vochat_client.Application;
import com.lipton.vochat_client.clients.VoChatClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class LoginController {
    private final Application application;
    private final VoChatClient client;
    private final String registeredUsername;

    public LoginController(Application application, String registeredUsername) {
        this.application = application;
        this.client = application.getVoChatClient();
        this.registeredUsername = registeredUsername;
    }

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Button loginButton;

    @FXML
    private Label messageLabel;

    @FXML
    private Button registerButton;

    @FXML
    private void initialize() {
        if (registeredUsername != null) {
            usernameField.setText(registeredUsername);
            messageLabel.setText("Аккаунт @" + registeredUsername + " создан. Теперь войдите.");
        }
        registerButton.setOnAction(_ -> register());
        loginButton.setOnAction(_ -> login());
    }

    @FXML
    private void register() {
        var view = application.loadRegisterView();
        application.refreshPage(view);
    }

    @FXML
    private void login() {
        var username = usernameField.getText();
        var password = passwordField.getText();

        if (username.isBlank() || password.isBlank()) {
            messageLabel.setText("Заполните все необходимые поля!");
            return;
        }

        messageLabel.setText("Отправлено на сервер");

        try {
            loginButton.setDisable(true);
            registerButton.setDisable(true);
            client
                    .loginAsync(username, password)
                    .whenComplete((response, error) -> {
                        Platform.runLater(() -> {
                            if (error != null) {
                                loginButton.setDisable(false);
                                registerButton.setDisable(false);
                                messageLabel.setText("Пришел ответ от сервера: " + error.getMessage());
                                return;
                            }

                            application.setToken(response.token());
                            application.setUserId(response.userId());
                            application.setUsername(username);
                            application.startEngine(response.userId());
                            application.startWs();
                            application.refreshPage();
                        });
                    });
        } catch (JsonProcessingException e) {
            loginButton.setDisable(false);
            registerButton.setDisable(false);
            messageLabel.setText("Не получилось отправить запрос на сервер (внутренняя ошибка): " + e.getMessage());
        }

    }


}
