package com.lipton.auth.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
}
