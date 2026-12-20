package com.zzyl.backend2.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token 认证核心服务：使用 HMAC-SHA256（HS256）签名的 JWT。
 * <p>
 * Token 通过请求头 {@code Authorization: Bearer <token>} 传递，只携带最小声明：
 * sub（用户 id）、iss（签发者）、iat（签发时间）、exp（过期时间）、jti（Token 唯一编号）。
 * <p>
 * 退出登录采用“内存撤销名单”：把 jti 记入名单直到其自然过期。
 * 名单只属于当前实例，重启后清空；多实例部署需要换成共享存储（如 Redis）。
 */
@Service
public class TokenAuthService {

    /** 签发结果：Token 字符串与过期时间（返回给前端用于本地过期判断） */
    public record IssuedToken(String value, Instant expiresAt) {
    }

    private final TokenProperties properties;
    private final UserRepository userRepository;
    private final Clock clock;
    private final MACSigner signer;
    private final MACVerifier verifier;
    /** 撤销名单：jti -> 该 Token 的过期时间；过期后可安全移除 */
    private final ConcurrentHashMap<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public TokenAuthService(TokenProperties properties, UserRepository userRepository, Clock clock) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.clock = clock;
        // HS256 要求密钥至少 32 字节，启动时即校验，避免运行期才暴露配置错误
        byte[] secret = properties.getSecret() == null
                ? new byte[0]
                : properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("app.auth.token.secret must be at least 32 bytes");
        }
        try {
            this.signer = new MACSigner(secret);
            this.verifier = new MACVerifier(secret);
        } catch (JOSEException e) {
            throw new IllegalStateException("Invalid app.auth.token.secret", e);
        }
    }

    /**
     * 登录成功后签发 Access Token。
     * 每次签发都生成随机 jti，使“退出登录”可以精确撤销这一个 Token。
     */
    public IssuedToken issue(Long userId) {
        purgeExpiredRevocations();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.getTtl());
        // 只放最小必要声明，不放用户名/邮箱等敏感信息（JWT 载荷可被 Base64 解码）
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(userId))
                .issuer(properties.getIssuer())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .jwtID(UUID.randomUUID().toString())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("Failed to sign access token", e);
        }
        return new IssuedToken(jwt.serialize(), expiresAt);
    }

    /**
     * 校验 Token 并返回当前用户；任何一步不通过都返回空（由调用方转成 401）。
     * 校验顺序：签名/声明 -> 撤销名单 -> 用户存在且启用。
     * 每次请求都查库，保证禁用账户、删除用户能立即生效。
     */
    public Optional<CurrentUser> authenticate(String token) {
        Optional<JWTClaimsSet> parsed = parseAndVerify(token);
        if (parsed.isEmpty()) {
            return Optional.empty();
        }
        JWTClaimsSet claims = parsed.get();
        // 已退出登录的 Token 即使签名正确、未过期也拒绝
        if (revokedTokens.containsKey(claims.getJWTID())) {
            return Optional.empty();
        }
        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        Optional<User> user = userRepository.findById(userId);
        if (user.isEmpty() || !user.get().isActive()) {
            return Optional.empty();
        }
        return Optional.of(new CurrentUser(userId));
    }

    /** 退出登录：把 Token 的 jti 加入撤销名单，使其立即失效；无效 Token 直接忽略（幂等） */
    public void revoke(String token) {
        Optional<JWTClaimsSet> parsed = parseAndVerify(token);
        if (parsed.isEmpty()) {
            return;
        }
        JWTClaimsSet claims = parsed.get();
        revokedTokens.put(claims.getJWTID(), claims.getExpirationTime().toInstant());
        purgeExpiredRevocations();
    }

    /** 清理已过期的撤销记录：Token 自然过期后无需再占用名单，防止内存无限增长 */
    private void purgeExpiredRevocations() {
        Instant now = clock.instant();
        revokedTokens.entrySet().removeIf(entry -> !now.isBefore(entry.getValue()));
    }

    /**
     * 解析并校验 JWT：算法必须为 HS256、签名正确、iss 匹配、未过期、sub/jti 非空。
     * 任何异常（格式错误、签名不符等）都视为无效，不向调用方泄露细节。
     */
    private Optional<JWTClaimsSet> parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            // 固定算法白名单，防止“算法混淆”类攻击（如把算法改成 none）
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            if (!jwt.verify(verifier)) {
                return Optional.empty();
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (!properties.getIssuer().equals(claims.getIssuer())) {
                return Optional.empty();
            }
            Date expiration = claims.getExpirationTime();
            if (expiration == null || !clock.instant().isBefore(expiration.toInstant())) {
                return Optional.empty();
            }
            String subject = claims.getSubject();
            if (subject == null || subject.isBlank()) {
                return Optional.empty();
            }
            String jwtId = claims.getJWTID();
            if (jwtId == null || jwtId.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(claims);
        } catch (ParseException | JOSEException e) {
            return Optional.empty();
        }
    }
}
