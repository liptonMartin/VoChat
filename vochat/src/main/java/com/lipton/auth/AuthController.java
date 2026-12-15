package com.lipton.auth;

import com.lipton.auth.app.AuthHandle;
import com.lipton.auth.models.JwtTokenDto;
import com.lipton.auth.models.LoginBody;
import com.lipton.auth.models.RegisterBody;
import com.lipton.auth.models.UserDto;
import com.lipton.ws.app.ChatWebSocketHandler;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthHandle authHandle;

    private final ChatWebSocketHandler wsHandler;


    @PostMapping("/register")
    public ResponseEntity<UserDto> register(@Valid @RequestBody RegisterBody body) {
        var username = body.username();
        var name = body.name();
        var surname = body.surname();
        var password = body.password();
        var confirmPassword = body.confirmPassword();

        var user = authHandle.handleRegister(username, name, surname, password, confirmPassword);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PostMapping("/login")
    public ResponseEntity<JwtTokenDto> login(@Valid @RequestBody LoginBody body) {
        var username = body.username();
        var password = body.password();

        var tokenDto = authHandle.handleLogin(username, password);
        return ResponseEntity.status(HttpStatus.OK).body(tokenDto);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt) {
        wsHandler.logout(UUID.fromString(jwt.getSubject()), jwt);
        return ResponseEntity.noContent().build();
    }


}
