package com.zzyl.backend2.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码散列器配置：全局唯一 {@link PasswordEncoder} Bean（BCrypt）。
 * BCrypt 自带随机盐与可调计算成本，同一密码每次散列结果不同，
 * 校验用 matches(明文, 散列) 而不是比较散列字符串。
 */
@Configuration
public class PasswordConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
