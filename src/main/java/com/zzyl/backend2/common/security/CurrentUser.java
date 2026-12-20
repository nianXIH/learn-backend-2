package com.zzyl.backend2.common.security;

/**
 * 当前登录用户的最小表示（只含用户 id）。
 * <p>
 * 由 CurrentUserArgumentResolver 根据 Bearer Token 解析后注入 Controller 方法参数，
 * 不接受客户端直接传值，从根源上避免“伪造 userId 操作他人数据”。
 */
public record CurrentUser(Long id) {
}
