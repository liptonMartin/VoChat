package com.lipton.chat.models;

import jakarta.validation.constraints.NotNull;

public record CancelSendingFileBody(
        @NotNull byte[] accumulationHash
) {
}
