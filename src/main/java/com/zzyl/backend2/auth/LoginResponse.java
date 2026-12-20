package com.zzyl.backend2.auth;

import com.zzyl.backend2.user.model.UserResponse;

/**
 * 登录成功响应体。
 *
 * @param accessToken JWT 字符串，后续请求放入 Authorization: Bearer 头
 * @param tokenType   固定为 "Bearer"
 * @param expiresIn   有效期秒数（与 app.auth.token.ttl 一致）
 * @param user        当前用户公开信息（不含密码散列）
 */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
