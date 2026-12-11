package com.lipton.contact.body;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ProcessInvitationBody(@NotNull UUID inviterId) {}
