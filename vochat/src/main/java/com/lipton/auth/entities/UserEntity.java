package com.lipton.auth.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.lipton.auth.models.UserDto;
import jakarta.persistence.*;
import lombok.Getter;

import java.util.UUID;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @Column(name = "user_id")
    @Getter
    private UUID userId;

    @Column(nullable = false, unique = true, length = 255)
    @Getter
    private String username;

    @Column(nullable = false, length = 255)
    private String name;

    @Column
    private String surname;

    @Column(nullable = false)
    @Getter
    @JsonIgnore
    private String password;

    protected UserEntity() {
    }

    public UserDto toUserDto() {
        return new UserDto(userId.toString(), username, name, surname);
    }
}
