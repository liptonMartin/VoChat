package com.lipton.user;

import com.lipton.auth.models.UserDto;
import com.lipton.chat.app.ChatHandle;
import com.lipton.chat.models.CreateRoomBody;
import com.lipton.chat.models.RoomDto;
import com.lipton.user.app.UserHandle;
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
@RequestMapping("api")
@RequiredArgsConstructor
public class UserController {
    private final UserHandle userHandle;

    @GetMapping("/users")
    public ResponseEntity<List<UserDto>> create(@AuthenticationPrincipal Jwt jwt) throws IOException {
        var userId = Optional
                .ofNullable(jwt.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Jwt subject is missing"));

        var users = userHandle.getUsers(UUID.fromString(userId));
        return ResponseEntity.status(HttpStatus.OK).body(users);
    }

}
