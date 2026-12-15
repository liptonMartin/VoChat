package com.lipton.chat;

import com.lipton.chat.app.ChatHandle;
import com.lipton.chat.models.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("api/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatHandle chatHandle;

    @PostMapping("/create")
    public ResponseEntity<RoomDto> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRoomBody body
    ) throws IOException {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var partnerId = body.partnerId();
        var algorithm = body.algorithm();
        var encryptMode = body.encryptMode();
        var paddingMode = body.paddingMode();
        BigInteger powNumber = body.powNumber(), root = body.root(), mod = body.mod();
        var roomDto = chatHandle.createRoom(
                UUID.fromString(userId), partnerId, powNumber, root, mod, algorithm, encryptMode, paddingMode
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(roomDto);
    }

    @PostMapping("/accept")
    public ResponseEntity<RoomDto> accept(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AcceptRoomBody body
    ) throws IOException {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        UUID roomId = body.roomId(), creatorId = body.creatorId();
        BigInteger powNumber = body.powNumber(), root = body.root(), mod = body.mod();
        var roomDto = chatHandle.acceptRoom(
                roomId, UUID.fromString(userId), creatorId, powNumber, root, mod
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(roomDto);
    }

    @GetMapping("/fetch/new")
    public ResponseEntity<List<RoomDto>> fetchNewRooms(@AuthenticationPrincipal Jwt jwt) {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var roomsDto = chatHandle.fetchNewRooms(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body(roomsDto);
    }

    @GetMapping("/fetch/accepted")
    public ResponseEntity<List<RoomDto>> getAcceptedRooms(@AuthenticationPrincipal Jwt jwt) {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var roomsDto = chatHandle.fetchAcceptedRooms(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body(roomsDto);
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteRoom(@AuthenticationPrincipal Jwt jwt, @RequestParam UUID roomId) {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        chatHandle.deleteRoom(UUID.fromString(userId), roomId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/send")
    public ResponseEntity<Void> sendMessage(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SendMessageBody body, @Valid @RequestParam UUID roomId
    ) {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        chatHandle.publishMessage(
                roomId,
                UUID.fromString(userId),
                body.message(),
                body.filename(),
                body.createdAt(),
                body.accumulationHash(),
                body.isFile(),
                body.currentChunk(),
                body.chunkCount(),
                body.initializationVector()
        );

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/send/cancel")
    public ResponseEntity<Void> cancelFileSending(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CancelSendingFileBody body,
            @Valid @RequestParam UUID roomId
    ) {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        chatHandle.cancelFileSending(UUID.fromString(userId), roomId, body.accumulationHash());
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<RoomDto> getRoom(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestParam UUID roomId
    ) {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var roomDto = chatHandle.getRoom(UUID.fromString(userId), roomId);

        return ResponseEntity.status(HttpStatus.OK).body(roomDto);
    }
}
