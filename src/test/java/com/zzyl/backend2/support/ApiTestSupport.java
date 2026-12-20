package com.zzyl.backend2.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 接口集成测试基类：启动完整 Spring 上下文 + MockMvc，连接真实 MySQL。
 * <p>
 * 提供：每个测试前清库（先 todos 后 users，避免外键报错）、
 * 注册/登录/拿 Token 的快捷方法。测试专用密钥仅用于测试，不是生产凭据。
 * 子类直接继承即可获得 mockMvc / objectMapper / jdbcTemplate。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties =
        "app.auth.token.secret=test-only-token-secret-0123456789abcdef0123456789abcdef")
public abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    /** 每个测试前清空数据，保证用例互不干扰；删除顺序受外键约束影响 */
    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM todos");
        jdbcTemplate.update("DELETE FROM users");
    }

    /** 发起注册请求，返回 ResultActions 供调用方继续断言 */
    protected ResultActions performRegister(String username, String email, String password, String nickname)
            throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", username);
        payload.put("email", email);
        payload.put("password", password);
        if (nickname != null) {
            payload.put("nickname", nickname);
        }
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }

    /** 登录并返回 accessToken 字符串 */
    protected String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }

    /** 常用组合：注册一个新用户并登录，返回 Token（邮箱/昵称按用户名推导） */
    protected String registerAndLogin(String username) throws Exception {
        performRegister(username, username + "@example.com", "password123", username)
                .andExpect(status().isCreated());
        return login(username, "password123");
    }

    /** 拼 Authorization 头的值：Bearer <token> */
    protected String bearer(String token) {
        return "Bearer " + token;
    }
}
