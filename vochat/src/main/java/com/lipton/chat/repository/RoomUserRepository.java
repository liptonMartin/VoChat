package com.lipton.chat.repository;

import com.lipton.chat.entities.RoomUserEntity;
import com.lipton.chat.entities.RoomUserId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface RoomUserRepository extends JpaRepository<RoomUserEntity, RoomUserId> {

    @Modifying
    @Query(value = """
                    INSERT INTO rooms_users (room_id, user_id)
                    VALUES (:roomId, :userId);
            """, nativeQuery = true)
    int insertRecord(
            @Param("roomId") UUID roomId,
            @Param("userId") UUID userId
    );
}
