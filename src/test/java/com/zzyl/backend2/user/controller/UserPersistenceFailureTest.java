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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 数据库操作失败时，账号接口必须返回 500 INTERNAL_ERROR，不能伪造成功（例如返回 Token 或 204），
 * 响应不得泄露底层异常细节，数据库中也不能出现不符合业务规则的数据。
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
}
