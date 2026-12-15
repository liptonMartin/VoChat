package com.lipton.ws.models;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.lipton.chat.payloads.*;

public record WsMessage(
        @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXTERNAL_PROPERTY, property = "type")
        @JsonSubTypes(value = {
                @JsonSubTypes.Type(value = NewRoomPayload.class, name = "NEW_CHAT"),
                @JsonSubTypes.Type(value = MessagePayload.class, name = "MESSAGE"),
                @JsonSubTypes.Type(value = AcceptRoomPayload.class, name = "ACCEPT_ROOM"),
                @JsonSubTypes.Type(value = DeleteRoomPayload.class, name = "DELETE_ROOM"),
                @JsonSubTypes.Type(value = UserOfflinePayload.class, name = "USER_OFFLINE"),
                @JsonSubTypes.Type(value = UserOnlinePayload.class, name = "USER_ONLINE"),
                @JsonSubTypes.Type(value = CancelSendingFilePayload.class, name = "CANCEL_SENDING_FILE"),
        }) WsPayload payload
) {
}
