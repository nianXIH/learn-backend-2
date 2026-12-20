package com.zzyl.backend2.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Token 相关配置，绑定 application.yml 中的 {@code app.auth.token.*}。
 * 由 {@link WebMvcConfig} 上的 {@code @EnableConfigurationProperties} 注册为 Bean。
 */
@ConfigurationProperties(prefix = "app.auth.token")
public class TokenProperties {

    /** HS256 签名密钥，至少 32 字节；必须由环境变量 AUTH_TOKEN_SECRET 提供，不入库 */
    private String secret;
    /** 签发者标识，校验 Token 时要求 iss 与其一致 */
    private String issuer = "backend2";
    /** Access Token 有效期，默认 30 分钟 */
    private Duration ttl = Duration.ofMinutes(30);

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public Duration getTtl() {
        return ttl;
    }

    public void setTtl(Duration ttl) {
        this.ttl = ttl;
    }
}
