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


public class RegisterController {
    private final Application application;
    private final VoChatClient client;

    public RegisterController(Application application) {
        this.application = application;
        this.client = application.getVoChatClient();
    }

    @FXML
    private TextField usernameField;

    @FXML
    private TextField nameField;

    @FXML
    private TextField surnameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private Label messageLabel;

    @FXML
    private Button registerButton;

    @FXML
    private Button backButton;

    @FXML
    private void initialize() {
        registerButton.setOnAction(_ -> register());
        backButton.setOnAction(_ -> application.refreshPage(application.loadLoginView()));
    }

    @FXML
    private void register() {
        var username = usernameField.getText();
        var name = nameField.getText();
        var surname = surnameField.getText();
        var password = passwordField.getText();
        var confirmPassword = confirmPasswordField.getText();

        if (username.isBlank() || name.isBlank() || password.isBlank() || confirmPassword.isBlank()) {
            messageLabel.setText("Заполните все необходимые поля!");
            return;
        }

        messageLabel.setText("Отправлено на сервер");

        try {
            registerButton.setDisable(true);
            backButton.setDisable(true);
            client
                    .registerAsync(username, name, surname, password, confirmPassword)
                    .whenComplete((response, error) -> {
                        Platform.runLater(() -> {
                            if (error != null) {
                                registerButton.setDisable(false);
                                backButton.setDisable(false);
                                messageLabel.setText("Пришел ответ от сервера: " + error.getMessage());
                                return;
                            }
                            var view = application.loadLoginView(response.username());
                            application.refreshPage(view);
                        });
                    });
        } catch (JsonProcessingException e) {
            registerButton.setDisable(false);
            backButton.setDisable(false);
            messageLabel.setText("Не получилось отправить запрос на сервер (внутренняя ошибка): " + e.getMessage());
        }
    }


}
