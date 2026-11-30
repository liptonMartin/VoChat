package com.lipton.user.app;

import com.lipton.auth.entities.UserEntity;
import com.lipton.auth.models.UserDto;
import com.lipton.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserHandle {
    private final UserRepository userRepository;

    public List<UserDto> getUsers(UUID userId) {
        var result = userRepository.findAllByUserIdNot(userId);

        return result.stream().map(UserEntity::toUserDto).toList();
    }
}
