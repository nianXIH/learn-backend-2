package com.zzyl.backend2;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/** 冒烟测试：验证 Spring 上下文能正常启动（依赖 MySQL 与测试密钥） */
@SpringBootTest
@TestPropertySource(properties =
        "app.auth.token.secret=test-only-token-secret-0123456789abcdef0123456789abcdef")
class Backend2ApplicationTests {

    @Test
    void contextLoads() {
    }
}
