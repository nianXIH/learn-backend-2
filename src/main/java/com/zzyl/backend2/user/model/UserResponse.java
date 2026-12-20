package com.zzyl.backend2.user.model;

import java.time.Instant;

/**
 * 用户公开信息响应 DTO：刻意不包含 passwordHash，
 * 所有返回用户信息的接口都通过 {@link #from(User)} 转换，从结构上杜绝密码散列外泄。
 */
public record UserResponse(
        Long id,
        String username,
        String email,
        String nickname,
        String status,
        Instant createdAt,
        Instant updatedAt
) {

    /** 实体 -> 响应 DTO 的唯一转换入口 */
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
