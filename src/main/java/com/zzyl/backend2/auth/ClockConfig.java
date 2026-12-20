package com.zzyl.backend2.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * 提供统一的 {@link Clock} Bean（UTC）。
 * 认证代码不直接调用 Instant.now()，而是注入 Clock，
 * 测试时可以换成固定时钟，精确验证“过期/未过期”边界。
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
