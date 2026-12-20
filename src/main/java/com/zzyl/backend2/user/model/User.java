package com.zzyl.backend2.user.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

/**
 * 用户实体，对应 users 表（字段名由驼峰自动映射为下划线列名）。
 * <p>
 * 注意：这是持久化实体，不直接返回给客户端；
 * 对外响应一律用 {@link UserResponse}，避免泄露 passwordHash。
 */
@TableName("users")
public class User {

    /** 主键，数据库自增 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 用户名，唯一（uk_users_username） */
    private String username;
    /** 邮箱，唯一（uk_users_email） */
    private String email;
    /** 昵称，可为空 */
    private String nickname;
    /** BCrypt 密码散列，绝不存明文、绝不返回给客户端 */
    private String passwordHash;
    /** 账户状态：ACTIVE 启用 / DISABLED 禁用 */
    private String status;
    private Instant createdAt;
    private Instant updatedAt;

    /** 是否启用；登录与每次 Token 认证都会检查 */
    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
