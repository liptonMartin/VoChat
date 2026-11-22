module com.lipton.vochat_client {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires com.fasterxml.jackson.databind;


    opens com.lipton.vochat_client to javafx.fxml;
    exports com.lipton.vochat_client;
    exports com.lipton.vochat_client.configs;
    opens com.lipton.vochat_client.configs to javafx.fxml;
    opens com.lipton.vochat_client.controllers to javafx.fxml;
    opens com.lipton.vochat_client.models to com.fasterxml.jackson.databind;
}