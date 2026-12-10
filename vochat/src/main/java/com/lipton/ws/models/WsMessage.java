package com.lipton.ws.models;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.lipton.chat.payloads.AcceptRoomPayload;
import com.lipton.chat.payloads.MessagePayload;
import com.lipton.chat.payloads.NewRoomPayload;
import com.lipton.chat.payloads.UserOfflinePayload;

public record WsMessage(
        @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXTERNAL_PROPERTY, property = "type")
        @JsonSubTypes(value = {
                @JsonSubTypes.Type(value = NewRoomPayload.class, name = "NEW_CHAT"),
                @JsonSubTypes.Type(value = MessagePayload.class, name = "MESSAGE"),
                @JsonSubTypes.Type(value = AcceptRoomPayload.class, name = "ACCEPT_ROOM"),
                @JsonSubTypes.Type(value = UserOfflinePayload.class, name = "USER_OFFLINE"),
        }) WsPayload payload
) {
}
