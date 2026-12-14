package com.lipton.chat.repository;

import com.lipton.auth.entities.UserEntity;
import com.lipton.chat.entities.RoomEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RoomRepository extends JpaRepository<RoomEntity, UUID> {

    @Modifying
    @Query("DELETE FROM RoomEntity r WHERE r.roomId = :roomId")
    int deleteRoom(@Param("roomId") UUID roomId);

    @Modifying
    @Query("UPDATE RoomEntity r SET r.partnerPowNumber = :partnerPowNumber WHERE r.roomId = :roomId")
    int updatePartnerPowNumber(@Param("partnerPowNumber") String partnerPowNumber, @Param("roomId") UUID roomId);

    @Query("""
            SELECT r
            FROM RoomEntity r
            WHERE (r.partnerId = :userId OR r.creatorId = :userId) AND r.partnerPowNumber IS NOT NULL
            """)
    List<RoomEntity> findAcceptedRooms(@Param("userId") UUID userId);

    @Query("""
                    SELECT r
                    FROM RoomEntity r
                     WHERE (r.partnerId = :userId OR r.creatorId = :userId) AND r.partnerPowNumber IS NULL
            """)
    List<RoomEntity> findNewRooms(@Param("userId") UUID userId);
}
