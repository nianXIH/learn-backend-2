package com.zzyl.backend2.user.model;

import java.time.Instant;

public record UserResponse(
        Long id,
        String username,
        String email,
        String nickname,
        String status,
        Instant createdAt,
        Instant updatedAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getNickname(),
                user.getStatus(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
