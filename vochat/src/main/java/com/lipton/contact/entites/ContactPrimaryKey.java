package com.lipton.contact.entites;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class ContactPrimaryKey implements Serializable {

    private UUID user1Id;
    private UUID user2Id;

    public ContactPrimaryKey() {}

    public ContactPrimaryKey(UUID user1Id, UUID user2Id) {
        this.user1Id = user1Id;
        this.user2Id = user2Id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ContactPrimaryKey that)) return false;

        return Objects.equals(user1Id, that.user1Id) && Objects.equals(user2Id, that.user2Id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(user1Id, user2Id);
    }
}
