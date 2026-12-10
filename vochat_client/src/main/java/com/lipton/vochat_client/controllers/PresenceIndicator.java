package com.lipton.vochat_client.controllers;

import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

final class PresenceIndicator extends Label {
    private final Circle dot = new Circle(3);

    PresenceIndicator() {
        setTextFill(Color.web("#616161"));
        setGraphic(dot);
        setOnline(null);
    }

    void setOnline(Boolean online) {
        if (online == null) {
            setText("статус неизвестен");
            dot.setFill(Color.GRAY);
        } else {
            setText(online ? "online" : "offline");
            dot.setFill(online ? Color.FORESTGREEN : Color.GRAY);
        }
    }
}
