package com.zzyl.backend2.user.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 注册请求体。注解即校验规则（Bean Validation），由 Controller 的 @Valid 触发；
 * 校验失败统一返回 400 VALIDATION_ERROR + details。密码长度上限 72 是 BCrypt 的字节限制。
 */
public record RegisterRequest(
        @NotBlank(message = "username must not be blank")
        @Size(min = 3, max = 50, message = "username must be between 3 and 50 characters")
        @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "username must contain only letters, digits and underscore")
        String username,
        @NotBlank(message = "email must not be blank")
        @Email(message = "email must be a valid email address")
        @Size(max = 100, message = "email must be at most 100 characters")
        String email,
        @NotBlank(message = "password must not be blank")
        @Size(min = 8, max = 72, message = "password must be between 8 and 72 characters")
        String password,
        @Size(max = 50, message = "nickname must be at most 50 characters")
        String nickname
) {
}
