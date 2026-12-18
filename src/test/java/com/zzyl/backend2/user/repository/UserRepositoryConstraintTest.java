package com.zzyl.backend2.user.repository;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.user.mapper.UserMapper;
import com.zzyl.backend2.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@TestPropertySource(properties =
        "app.auth.token.secret=test-only-token-secret-0123456789abcdef0123456789abcdef")
class UserRepositoryConstraintTest {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private MyBatisPlusUserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM todos");
        jdbcTemplate.update("DELETE FROM users");
    }

    private User newUser(String username, String email) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash("$2a$10$dummyHashForConstraintTests0000000000000000000000000000000");
        user.setStatus("ACTIVE");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return user;
    }

    @Test
    void duplicateUsernameViolatesUniqueConstraint() {
        userMapper.insert(newUser("alice", "alice@example.com"));
        assertThrows(DuplicateKeyException.class,
                () -> userMapper.insert(newUser("alice", "other@example.com")));
    }

    @Test
    void duplicateEmailViolatesUniqueConstraint() {
        userMapper.insert(newUser("alice", "alice@example.com"));
        assertThrows(DuplicateKeyException.class,
                () -> userMapper.insert(newUser("bob", "alice@example.com")));
    }

    @Test
    void repositoryTranslatesUniqueViolationToBusinessConflict() {
        userRepository.save(newUser("alice", "alice@example.com"));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userRepository.save(newUser("alice", "other@example.com")));
        assertEquals(ErrorCode.USERNAME_TAKEN, ex.getErrorCode());
    }

    @Test
    void transactionRollsBackWhenExceptionThrown() {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        assertThrows(IllegalStateException.class, () -> transactionTemplate.executeWithoutResult(status -> {
            userMapper.insert(newUser("rollback_user", "rollback@example.com"));
            Integer inside = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE username = 'rollback_user'", Integer.class);
            assertEquals(1, inside);
            throw new IllegalStateException("force rollback");
        }));
        Integer after = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username = 'rollback_user'", Integer.class);
        assertEquals(0, after);
    }
}
