package com.lipton.chat.repository;

import com.lipton.chat.entities.RoomEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface RoomRepository extends JpaRepository<RoomEntity, UUID> {

    @Modifying
    @Query("UPDATE RoomEntity r SET r.partnerPowNumber = :partnerPowNumber WHERE r.roomId = :roomId")
    int updatePartnerPowNumber(@Param("partnerPowNumber") String partnerPowNumber, @Param("roomId") UUID roomId);

}
