package com.zzyl.backend2.user.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UserService 单元测试：Mockito 模拟仓储 + 真实 BCrypt（cost=4 加快测试），
 * 覆盖注册散列/唯一预检、登录各种失败分支、禁用账户、改资料与改密码规则。
 */
class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        userService = new UserService(userRepository, passwordEncoder);
    }

    /** 构造“已存在”用户，密码用真实 BCrypt 散列，便于验证匹配逻辑 */
    private User existingUser(String username, String email, String rawPassword) {
        User user = new User();
        user.setId(10L);
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setStatus("ACTIVE");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return user;
    }

    @Test
    void registerHashesPasswordAndSetsDefaults() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User user = userService.register("alice", "alice@example.com", "password123", "Alice");

        assertNotEquals("password123", user.getPasswordHash());
        assertTrue(passwordEncoder.matches("password123", user.getPasswordHash()));
        assertEquals("ACTIVE", user.getStatus());
        assertNotNull(user.getCreatedAt());
        assertNotNull(user.getUpdatedAt());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(existingUser("alice", "a@example.com", "password123")));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register("alice", "other@example.com", "password123", null));
        assertEquals(ErrorCode.USERNAME_TAKEN, ex.getErrorCode());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.findByUsername("bob")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(existingUser("alice", "alice@example.com", "password123")));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register("bob", "alice@example.com", "password123", null));
        assertEquals(ErrorCode.EMAIL_TAKEN, ex.getErrorCode());
    }

    @Test
    void authenticateReturnsUserForValidCredentials() {
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(existingUser("alice", "alice@example.com", "password123")));

        User result = userService.authenticate("alice", "password123");

        assertEquals("alice", result.getUsername());
    }

    @Test
    void authenticateRejectsWrongPassword() {
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(existingUser("alice", "alice@example.com", "password123")));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.authenticate("alice", "wrong-password"));
        assertEquals(ErrorCode.INVALID_CREDENTIALS, ex.getErrorCode());
        assertEquals("Invalid username or password", ex.getMessage());
    }

    @Test
    void authenticateRejectsUnknownUserWithSameErrorAsWrongPassword() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.authenticate("ghost", "password123"));
        assertEquals(ErrorCode.INVALID_CREDENTIALS, ex.getErrorCode());
        assertEquals("Invalid username or password", ex.getMessage());
    }

    @Test
    void authenticateRejectsDisabledUser() {
        User disabled = existingUser("alice", "alice@example.com", "password123");
        disabled.setStatus("DISABLED");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(disabled));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.authenticate("alice", "password123"));
        assertEquals(ErrorCode.ACCOUNT_DISABLED, ex.getErrorCode());
    }

    @Test
    void updateProfileChangesEmailAndNickname() {
        User alice = existingUser("alice", "alice@example.com", "password123");
        when(userRepository.findById(10L)).thenReturn(Optional.of(alice));
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User updated = userService.updateProfile(10L, "new@example.com", "NewName");

        assertEquals("new@example.com", updated.getEmail());
        assertEquals("NewName", updated.getNickname());
    }

    @Test
    void updateProfileWithNoFieldsThrowsValidationError() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateProfile(10L, null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateProfileRejectsEmailUsedByAnotherUser() {
        User alice = existingUser("alice", "alice@example.com", "password123");
        User bob = existingUser("bob", "bob@example.com", "password123");
        bob.setId(20L);
        when(userRepository.findById(10L)).thenReturn(Optional.of(alice));
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateProfile(10L, "bob@example.com", null));
        assertEquals(ErrorCode.EMAIL_TAKEN, ex.getErrorCode());
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        when(userRepository.findById(10L))
                .thenReturn(Optional.of(existingUser("alice", "alice@example.com", "password123")));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(10L, "wrong-current", "newPassword123"));
        assertEquals(ErrorCode.INVALID_CURRENT_PASSWORD, ex.getErrorCode());
    }

    @Test
    void changePasswordUpdatesHash() {
        User alice = existingUser("alice", "alice@example.com", "password123");
        when(userRepository.findById(10L)).thenReturn(Optional.of(alice));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.changePassword(10L, "password123", "newPassword123");

        assertTrue(passwordEncoder.matches("newPassword123", alice.getPasswordHash()));
        verify(userRepository).save(alice);
    }

    @Test
    void changePasswordRejectsSamePassword() {
        when(userRepository.findById(10L))
                .thenReturn(Optional.of(existingUser("alice", "alice@example.com", "password123")));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(10L, "password123", "password123"));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }
}
