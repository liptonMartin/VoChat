module com.lipton.vochat_client {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.lipton.vochat_client to javafx.fxml;
    exports com.lipton.vochat_client;
}