package com.lipton.chat.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lipton.auth.repository.UserRepository;
import com.lipton.chat.entities.RoomEntity;
import com.lipton.chat.models.Algorithm;
import com.lipton.chat.models.EncryptMode;
import com.lipton.chat.models.PaddingMode;
import com.lipton.chat.models.RoomDto;
import com.lipton.chat.payloads.AcceptRoomPayload;
import com.lipton.chat.payloads.CancelSendingFilePayload;
import com.lipton.chat.payloads.DeleteRoomPayload;
import com.lipton.chat.payloads.MessagePayload;
import com.lipton.chat.payloads.NewRoomPayload;
import com.lipton.chat.repository.RoomRepository;
import com.lipton.rabbit.RabbitMqProducer;
import com.lipton.rabbit.payloads.RabbitMessagePayload;
import com.lipton.ws.app.ChatWebSocketHandler;
import com.lipton.ws.models.WsMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatHandle {

    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final ChatWebSocketHandler wsChatHandler;
    private final RabbitMqProducer producer;
    private final ObjectMapper mapper;
    private final Clock clock;

    @Transactional
    public RoomDto createRoom(
            UUID creatorId,
            UUID partnerId,
            BigInteger powNumber,
            BigInteger root,
            BigInteger mod,
            Algorithm algorithm,
            EncryptMode encryptMode,
            PaddingMode paddingMode
    ) throws IOException {
        log.info("[{}] Starting create room with partner {}", creatorId, partnerId);

        var instant = clock.instant().toEpochMilli();

        var roomId = UUID.ofEpochMillis(instant);
        var roomEntity = new RoomEntity(
                roomId,
                creatorId,
                partnerId,
                powNumber.toString(),
                root.toString(),
                mod.toString(),
                algorithm,
                encryptMode,
                paddingMode
        );

        log.info("[{}] Saving room in DB", creatorId);
        roomRepository.save(roomEntity);
        log.info("[{}] Successfully created room in DB", creatorId);

        var isOnlineCreator = wsChatHandler.isUserOnline(creatorId);
        var isOnlinePartner = wsChatHandler.isUserOnline(partnerId);
        var roomDto = new RoomDto(
                roomId,
                creatorId,
                partnerId,
                powNumber,
                null,
                root,
                mod,
                algorithm,
                encryptMode,
                paddingMode,
                isOnlineCreator,
                isOnlinePartner
        );
        var newRoomPayload = new NewRoomPayload(roomId, creatorId, powNumber, root, mod);
        var wsMessage = new WsMessage(newRoomPayload);

        wsChatHandler.sendMessage(creatorId, wsMessage);
        wsChatHandler.sendMessage(partnerId, wsMessage);

        log.info("[{}] Successfully created room with partner {}", creatorId, partnerId);
        return roomDto;
    }

    @Transactional
    public RoomDto acceptRoom(
            UUID roomId, UUID partnerId, UUID creatorId, BigInteger powNumber, BigInteger root, BigInteger mod
    ) throws IOException {
        log.info("[{}] Starting accept room {}", partnerId, roomId);
        var roomEntity = roomRepository
                .findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room does not exist"));

        var isOnlineCreator = wsChatHandler.isUserOnline(creatorId);
        var isOnlinePartner = wsChatHandler.isUserOnline(partnerId);

        var roomDto = roomEntity.toRoomDto(isOnlineCreator, isOnlinePartner);

        if (isNotEqualRoom(roomDto, partnerId, creatorId, root, mod)) {
            log.error("[user: {}][room: {}] room details not equal. In DB: {}", partnerId, roomId, roomDto);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid room details");
        }

        var updated = roomRepository.updatePartnerPowNumber(powNumber.toString(), roomId);
        if (updated != 1) {
            log.error("[user: {}][room: {}] Failed to updated in DB", partnerId, roomId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Error while updating room");
        }

        var acceptRoomPayload = new AcceptRoomPayload(roomId, powNumber.toString(), mod.toString());
        var wsMessage = new WsMessage(acceptRoomPayload);

        wsChatHandler.sendMessage(creatorId, wsMessage);

        log.info("[user: {}][room: {}] Successfully accepted room", partnerId, roomId);
        return roomDto;
    }

    @Transactional
    public void deleteRoom(UUID userId, UUID roomId) {
        var room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room does not exist"));

        if (!userId.equals(room.getCreatorId()) && !userId.equals(room.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not a member of this room");
        }
        if (roomRepository.deleteRoom(roomId) == 0) {
            return;
        }

        var message = new WsMessage(new DeleteRoomPayload(roomId, userId));
        for (var participantId : List.of(room.getCreatorId(), room.getPartnerId())) {
            try {
                wsChatHandler.sendMessage(participantId, message);
            } catch (IOException e) {
                log.warn("Failed to send DELETE_ROOM for room {} to {}", roomId, participantId, e);
            }
        }
    }

    public List<RoomDto> fetchAcceptedRooms(UUID userId) {
        log.info("[{}] Starting get accepted rooms", userId);

        var newRooms = roomRepository.findAcceptedRooms(userId);

        log.info("[{}] Successfully got accepted rooms", userId);

        return newRooms.stream().map(this::fromRoomEntity).toList();
    }

    public List<RoomDto> fetchNewRooms(UUID userId) {
        log.info("[{}] Starting fetch new rooms", userId);

        var newRooms = roomRepository.findNewRooms(userId);

        log.info("[{}] Successfully fetched new rooms", userId);

        return newRooms.stream().map(this::fromRoomEntity).toList();
    }

    public void publishMessage(
            UUID roomId,
            UUID senderId,
            byte[] message,
            String filename,
            long createdAt,
            byte[] accumulationHash,
            boolean isFile,
            int currentChunk,
            int chunkCount,
            byte[] initializationVector
    ) {
        var userEntity = userRepository
                .findById(senderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "sender not found"));

        var payload = new RabbitMessagePayload(
                roomId,
                message,
                senderId,
                userEntity.getUsername(),
                filename,
                createdAt,
                accumulationHash,
                isFile,
                currentChunk,
                chunkCount,
                initializationVector
        );
        producer.send(roomId, payload);
    }

    public void sendMessage(
            UUID roomId,
            UUID senderId,
            String senderUsername,
            String filename,
            byte[] message,
            long createdAt,
            byte[] accumulationHash,
            boolean isFile,
            int currentChunk,
            int chunkCount,
            byte[] initializationVector
    ) throws IOException {
        log.debug("Sending message to room {}", roomId);

        var roomEntity = roomRepository.findById(roomId).orElse(null);
        if (roomEntity == null) {
            return;
        }
        var creatorId = roomEntity.getCreatorId();
        var partnerId = roomEntity.getPartnerId();

        var isOnlineCreator = wsChatHandler.isUserOnline(creatorId);
        var isOnlinePartner = wsChatHandler.isUserOnline(partnerId);
        log.debug("Participants of chat status: is {} online: {}, is {} online: {}", creatorId, isOnlineCreator, partnerId, isOnlinePartner);
        if (isOnlineCreator && isOnlinePartner) {
            var payload = new MessagePayload(
                    roomId,
                    senderId,
                    senderUsername,
                    filename,
                    message,
                    createdAt,
                    accumulationHash,
                    isFile,
                    currentChunk,
                    chunkCount,
                    initializationVector
            );
            var wsMessage = new WsMessage(payload);
            if (!isFile || !senderId.equals(creatorId)) {
                wsChatHandler.sendMessage(creatorId, wsMessage);
            }
            if (!isFile || !senderId.equals(partnerId)) {
                wsChatHandler.sendMessage(partnerId, wsMessage);
            }
        }
    }

    public void cancelFileSending(UUID userId, UUID roomId, byte[] accumulationHash) {
        var room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room does not exist"));

        if (!userId.equals(room.getCreatorId()) && !userId.equals(room.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not a member of this room");
        }

        var recipientId = userId.equals(room.getCreatorId()) ? room.getPartnerId() : room.getCreatorId();
        var message = new WsMessage(new CancelSendingFilePayload(roomId, accumulationHash));
        try {
            wsChatHandler.sendMessage(recipientId, message);
        } catch (IOException e) {
            log.warn("Failed to send CANCEL_SENDING_FILE for room {} to {}", roomId, recipientId, e);
        }
    }

    public RoomDto getRoom(UUID userId, UUID roomId) {
        log.info("[{}] Starting get room {}", userId, roomId);

        var roomEntity = roomRepository
                .findById(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Room does not exist"));

        var creatorId = roomEntity.getCreatorId();
        var partnerId = roomEntity.getPartnerId();

        if (!Objects.equals(userId, creatorId) && !Objects.equals(userId, partnerId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User don't have permissions for get this room");

        var isOnlineCreator = wsChatHandler.isUserOnline(creatorId);
        var isOnlinePartner = wsChatHandler.isUserOnline(partnerId);

        return roomEntity.toRoomDto(isOnlineCreator, isOnlinePartner);
    }

    private RoomDto fromRoomEntity(RoomEntity roomEntity) {
        UUID creatorId = roomEntity.getCreatorId(), partnerId = roomEntity.getPartnerId();
        var isOnlineCreator = wsChatHandler.isUserOnline(creatorId);
        var isOnlinePartner = wsChatHandler.isUserOnline(partnerId);
        return roomEntity.toRoomDto(isOnlineCreator, isOnlinePartner);
    }


    private boolean isNotEqualRoom(RoomDto room, UUID partnerId, UUID creatorId, BigInteger root, BigInteger mod) {
        return !Objects.equals(room.partnerId(), partnerId)
                || !Objects.equals(room.creatorId(), creatorId)
                || room.root().compareTo(root) != 0
                || room.mod().compareTo(mod) != 0;
    }
}
