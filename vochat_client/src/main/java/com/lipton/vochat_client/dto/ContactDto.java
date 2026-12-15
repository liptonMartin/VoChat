package com.lipton.vochat_client.dto;

import java.util.UUID;

public record ContactDto(
        UUID inviterId, String inviterUsername, UUID inviteeId, String inviteeUsername, Status status, boolean online
) {
    public enum Status {
        PENDING,
        ACCEPTED
    }

    public UUID peerId(UUID currentUserId) {
        return currentUserId.equals(inviterId) ? inviteeId : inviterId;
    }

    public String peerUsername(UUID currentUserId) {
        return currentUserId.equals(inviterId) ? inviteeUsername : inviterUsername;
    }
}
