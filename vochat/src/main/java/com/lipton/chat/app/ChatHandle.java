package com.lipton.chat.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.chat.entities.RoomEntity;
import com.lipton.chat.models.RoomDto;
import com.lipton.chat.repository.RoomRepository;
import com.lipton.chat.repository.RoomUserRepository;
import com.lipton.ws.app.ChatWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Clock;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ChatHandle {

    private final RoomRepository roomRepository;
    private final RoomUserRepository roomUserRepository;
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

        var roomDto = new RoomDto(roomId, creatorId, partnerId, powNumber, root, mod);
        var roomDtoJson = mapper.writeValueAsString(roomDto);

        wsChatHandler.sendMessage(creatorId, roomDtoJson);
        wsChatHandler.sendMessage(partnerId, roomDtoJson);

        return roomDto;
    }
}
