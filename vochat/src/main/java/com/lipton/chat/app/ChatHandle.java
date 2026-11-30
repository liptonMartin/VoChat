package com.lipton.chat.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.chat.entities.RoomEntity;
import com.lipton.chat.models.RoomDto;
import com.lipton.chat.repository.RoomRepository;
import com.lipton.ws.app.ChatWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Clock;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ChatHandle {

    private final RoomRepository roomRepository;
    private final ChatWebSocketHandler wsChatHandler;
    private final ObjectMapper mapper;
    private final Clock clock;

    @Transactional
    public RoomDto createRoom(
            UUID creatorId, UUID partnerId, BigInteger powNumber, BigInteger root, BigInteger mod
    ) throws IOException {
        var instant = clock.instant().toEpochMilli();

        var roomId = UUID.ofEpochMillis(instant);
        var roomEntity = new RoomEntity(roomId, creatorId, partnerId, powNumber.toString(), root.toString(), mod.toString());

        roomRepository.save(roomEntity);

        var roomDto = new RoomDto(roomId, creatorId, partnerId, powNumber, null, root, mod);
        var roomDtoJson = mapper.writeValueAsString(roomDto);

        wsChatHandler.sendMessage(creatorId, roomDtoJson);
        wsChatHandler.sendMessage(partnerId, roomDtoJson);

        return roomDto;
    }

    @Transactional
    public RoomDto acceptRoom(
            UUID roomId, UUID partnerId, UUID creatorId, BigInteger powNumber, BigInteger root, BigInteger mod
    ) throws IOException {
        var roomEntity = roomRepository
                .findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room does not exist"));

        var roomDto = roomEntity.toRoomDto();

        if (isNotEqualRoom(roomDto, partnerId, creatorId, root, mod))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid room details");

        var updated = roomRepository.updatePartnerPowNumber(powNumber.toString(), roomId);
        if (updated != 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Error while updating room");

        return roomDto;
    }

    private boolean isNotEqualRoom(RoomDto room, UUID partnerId, UUID creatorId, BigInteger root, BigInteger mod) {
        return room.partnerId() != partnerId
                || room.creatorId() != creatorId
                || room.root().compareTo(root) != 0
                || room.mod().compareTo(mod) != 0;
    }
}
