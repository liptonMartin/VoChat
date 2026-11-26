package com.lipton.chat.app;

import com.lipton.chat.entities.RoomEntity;
import com.lipton.chat.models.RoomDto;
import com.lipton.chat.repository.RoomRepository;
import com.lipton.chat.repository.RoomUserRepository;
import com.lipton.ws.app.ChatWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Clock;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ChatHandle {

    private final RoomRepository roomRepository;
    private final RoomUserRepository roomUserRepository;
    private final ChatWebSocketHandler wsChatHandler;
    private final Clock clock;

    @Transactional
    public RoomDto createRoom(UUID ownerId, String roomName) throws IOException {
        var instant = clock.instant().toEpochMilli();

        var roomId = UUID.ofEpochMillis(instant);
        var room = new RoomEntity(roomId, roomName);

        roomRepository.save(room);
        roomUserRepository.insertRecord(roomId, ownerId);

        wsChatHandler.sendMessage(ownerId, roomName);

        return new RoomDto(roomId, roomName);
    }
}
