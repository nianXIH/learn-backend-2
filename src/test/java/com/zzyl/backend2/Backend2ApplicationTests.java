package com.zzyl.backend2;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties =
        "app.auth.token.secret=test-only-token-secret-0123456789abcdef0123456789abcdef")
class Backend2ApplicationTests {

    @Test
    void contextLoads() {
    }
}
