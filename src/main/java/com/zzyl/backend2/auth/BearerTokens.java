package com.zzyl.backend2.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

/**
 * 从请求头 {@code Authorization: Bearer <token>} 中提取 Token 的工具类。
 * 只负责“取出来”，不做任何校验；校验由 {@link TokenAuthService} 完成。
 */
public final class BearerTokens {

    private static final String PREFIX = "Bearer ";

    private BearerTokens() {
    }

    /** 提取 Token；请求头缺失、前缀不符或 Token 为空时返回 null（前缀匹配忽略大小写） */
    public static String extract(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return null;
        }
        String token = header.substring(PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
