package com.lipton.chat.repository;

import com.lipton.chat.entities.RoomUserEntity;
import com.lipton.chat.entities.RoomUserId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomUserRepository extends JpaRepository<RoomUserEntity, RoomUserId> {
}
