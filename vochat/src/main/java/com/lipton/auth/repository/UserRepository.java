package com.lipton.auth.repository;

import com.lipton.auth.entities.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    @Modifying
    @Query(value = """
                    INSERT INTO users (user_id, username, name, surname, password)
                    VALUES (:userId, :username, :name, :surname, :password)
                    ON CONFLICT DO NOTHING;
            """, nativeQuery = true)
    int insertUniqueUser(
            @Param("userId") UUID userId,
            @Param("username") String username,
            @Param("name") String name,
            @Param("surname") String surname,
            @Param("password") String password
    );

    Optional<UserEntity> findByUsername(String username);

    List<UserEntity> findAllByUserIdNot(UUID userId);
}
