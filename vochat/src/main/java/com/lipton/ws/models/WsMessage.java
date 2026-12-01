package com.lipton.ws.models;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.lipton.chat.payloads.NewRoomPayload;

public record WsMessage(
        @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXTERNAL_PROPERTY, property = "type")
        @JsonSubTypes({
                @JsonSubTypes.Type(value = NewRoomPayload.class, name = "NEW_CHAT")
        }) WsPayload payload
) {
}
