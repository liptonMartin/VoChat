package com.lipton.contact.entites;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class ContactPrimaryKey implements Serializable {

    private UUID inviterId;
    private UUID inviteeId;

    public ContactPrimaryKey() {}

    public ContactPrimaryKey(UUID inviterId, UUID inviteeId) {
        this.inviterId = inviterId;
        this.inviteeId = inviteeId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ContactPrimaryKey that)) return false;

        return Objects.equals(inviterId, that.inviterId) && Objects.equals(inviteeId, that.inviteeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(inviterId, inviteeId);
    }
}
