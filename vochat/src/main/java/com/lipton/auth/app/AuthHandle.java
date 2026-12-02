package com.lipton.auth.app;

import com.lipton.auth.entities.UserEntity;
import com.lipton.auth.models.JwtTokenDto;
import com.lipton.auth.models.UserDto;
import com.lipton.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AuthHandle {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtHandle jwtHandle;
    private final Clock clock;

    @Transactional
    public UserDto handleRegister(String username, String name, String surname, String password, String confirmPassword) {
        if (!Objects.equals(password, confirmPassword))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords are not equal");

        if (username.length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username must not exceed 255 characters");

        var instant = clock.instant().toEpochMilli();

        var hashPassword = passwordEncoder.encode(password);
        var userId = UUID.ofEpochMillis(instant);
        var inserted = userRepository.insertUniqueUser(userId, username, name, surname, hashPassword);

        if (inserted == 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username already exists");

        return new UserDto(userId.toString(), username, name, surname);
    }

    public JwtTokenDto handleLogin(String username, String password) {
        var optionalUser = userRepository.findByUsername(username);

        var hashPassword = optionalUser.map(UserEntity::getPassword).orElse("some_user_password");

        if (!passwordEncoder.matches(password, hashPassword))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");

        var user = optionalUser.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));


        var userId = user.getUserId();
        var token = jwtHandle.generateJwtToken(userId);

        return new JwtTokenDto(userId, token);
    }
}
