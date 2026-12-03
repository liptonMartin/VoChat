package com.lipton.chat.payloads;

import com.lipton.ws.models.WsPayload;

public record MessagePayload(byte[] message) implements WsPayload {
}
