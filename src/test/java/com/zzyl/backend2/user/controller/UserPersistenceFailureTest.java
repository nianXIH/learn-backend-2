package com.zzyl.backend2.user.controller;

import com.zzyl.backend2.auth.TokenAuthService;
import com.zzyl.backend2.support.ApiTestSupport;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 数据库操作失败时，账号接口必须返回 500 INTERNAL_ERROR，不能伪造成功（例如返回 Token 或 204），
 * 响应不得泄露底层异常细节，数据库中也不能出现不符合业务规则的数据。
 *
 * <p>说明：测试用 @MockitoBean 替换 UserRepository 模拟数据库访问异常，Repository.save 不会真正写库，
 * 因此测试中的 JDBC 断言用于确认失败路径没有额外写入，并保留回归价值；
 * 真实数据库约束异常与事务回滚由 UserRepositoryConstraintTest 验证。</p>
 */
class UserPersistenceFailureTest extends ApiTestSupport {

    @MockitoBean
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenAuthService tokenAuthService;

    @Test
    void registerReturns500AndCreatesNoUserWhenDatabaseWriteFails() throws Exception {
        when(userRepository.findByUsername("db_reg_user")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("db_reg_user@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "db_reg_user",
                                "email", "db_reg_user@example.com",
                                "password", "password123"))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andReturn();

        verify(userRepository).save(any(User.class));
        assertFalse(result.getResponse().getContentAsString().contains("jdbc connection refused"));
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        assertEquals(0, count);
    }

    @Test
    void loginReturns500InsteadOfTokenWhenDatabaseReadFails() throws Exception {
        when(userRepository.findByUsername("db_login_user"))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "db_login_user",
                                "password", "password123"))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(content().string(not(containsString("jdbc connection refused"))));
    }

    @Test
    void changePasswordReturns500AndKeepsOldHashWhenDatabaseWriteFails() throws Exception {
        String oldHash = passwordEncoder.encode("oldPassword123");
        jdbcTemplate.update("INSERT INTO users (username, email, nickname, password_hash, status, created_at, updated_at) "
                        + "VALUES ('db_pwd_user', 'db_pwd_user@example.com', 'db_pwd_user', ?, 'ACTIVE', NOW(6), NOW(6))",
                oldHash);
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = 'db_pwd_user'", Long.class);

        User stored = new User();
        stored.setId(userId);
        stored.setUsername("db_pwd_user");
        stored.setEmail("db_pwd_user@example.com");
        stored.setPasswordHash(oldHash);
        stored.setStatus("ACTIVE");
        when(userRepository.findById(userId)).thenReturn(Optional.of(stored));
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataAccessResourceFailureException("disk full"));

        String token = tokenAuthService.issue(userId).value();

        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "oldPassword123",
                                "newPassword", "newPassword456"))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("disk full"))));

        verify(userRepository).save(any(User.class));
        String storedHashAfter = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM users WHERE id = ?", String.class, userId);
        assertEquals(oldHash, storedHashAfter);
    }

    @Test
    void getMeReturns500WhenDatabaseReadFails() throws Exception {
        String hash = passwordEncoder.encode("oldPassword123");
        jdbcTemplate.update("INSERT INTO users (username, email, nickname, password_hash, status, created_at, updated_at) "
                        + "VALUES ('db_me_user', 'db_me_user@example.com', 'db_me_user', ?, 'ACTIVE', NOW(6), NOW(6))",
                hash);
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = 'db_me_user'", Long.class);
        when(userRepository.findById(userId))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));
        String token = tokenAuthService.issue(userId).value();

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("jdbc connection refused"))));
    }

    @Test
    void updateProfileReturns500AndKeepsOriginalDataWhenDatabaseWriteFails() throws Exception {
        String hash = passwordEncoder.encode("oldPassword123");
        jdbcTemplate.update("INSERT INTO users (username, email, nickname, password_hash, status, created_at, updated_at) "
                        + "VALUES ('db_profile_user', 'db_profile_user@example.com', 'original nickname', ?, 'ACTIVE', NOW(6), NOW(6))",
                hash);
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = 'db_profile_user'", Long.class);

        User stored = new User();
        stored.setId(userId);
        stored.setUsername("db_profile_user");
        stored.setEmail("db_profile_user@example.com");
        stored.setNickname("original nickname");
        stored.setPasswordHash(hash);
        stored.setStatus("ACTIVE");
        when(userRepository.findById(userId)).thenReturn(Optional.of(stored));
        when(userRepository.findByEmail("db_profile_new@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));
        String token = tokenAuthService.issue(userId).value();

        mockMvc.perform(patch("/api/users/me")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "db_profile_new@example.com",
                                "nickname", "changed nickname"))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("jdbc connection refused"))));

        verify(userRepository).save(any(User.class));
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT email, nickname FROM users WHERE id = ?", userId);
        assertEquals("db_profile_user@example.com", row.get("email"));
        assertEquals("original nickname", row.get("nickname"));
    }
}
