package com.lipton.chat.payloads;

import com.lipton.ws.models.WsPayload;

import java.util.UUID;

public record UserOfflinePayload(UUID userId) implements WsPayload {}
