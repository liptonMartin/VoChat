module com.lipton.vochat_client {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires java.net.http;
    requires com.fasterxml.jackson.databind;
    requires static lombok;
    requires org.slf4j;
    requires java.sql;
    requires org.xerial.sqlitejdbc;
    requires com.google.common;

    opens com.lipton.vochat_client to javafx.fxml;
    exports com.lipton.vochat_client;
    exports com.lipton.vochat_client.configs;
    exports com.lipton.vochat_client.views;
    exports com.lipton.vochat_client.clients;
    opens com.lipton.vochat_client.configs to javafx.fxml;
    opens com.lipton.vochat_client.controllers to javafx.fxml;
    opens com.lipton.vochat_client.views to com.fasterxml.jackson.databind;
    exports com.lipton.vochat_client.bodies;
    opens com.lipton.vochat_client.bodies to com.fasterxml.jackson.databind;
    exports com.lipton.vochat_client.dto;
    opens com.lipton.vochat_client.dto to com.fasterxml.jackson.databind;
    opens com.lipton.vochat_client.payloads to com.fasterxml.jackson.databind;
    exports com.lipton.vochat_client.models;
    exports com.lipton.vochat_client.handles;
    exports com.lipton.vochat_client.crypto.context;
    exports com.lipton.vochat_client.crypto.models;
}
