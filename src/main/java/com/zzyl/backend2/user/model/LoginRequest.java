package com.zzyl.backend2.user.model;

import jakarta.validation.constraints.NotBlank;

/** 登录请求体：只要求用户名/密码非空；是否正确由 UserService.authenticate 判断 */
public record LoginRequest(
        @NotBlank(message = "username must not be blank")
        String username,
        @NotBlank(message = "password must not be blank")
        String password
) {
}
