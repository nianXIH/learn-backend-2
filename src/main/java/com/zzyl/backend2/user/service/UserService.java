package com.zzyl.backend2.user.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

/**
 * 用户业务逻辑：注册、登录校验、资料查询/修改、修改密码。
 * <p>
 * 安全要点：
 * <ul>
 *   <li>密码只保存 BCrypt 散列，任何响应都不返回 passwordHash；</li>
 *   <li>用户名/邮箱唯一性做“应用层预检 + 数据库唯一约束”双重保障；</li>
 *   <li>登录失败不区分“用户不存在”和“密码错误”，避免泄露账号是否存在。</li>
 * </ul>
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    /** 用于“用户不存在”时假装做一次密码比对，均衡响应耗时，防止时序探测账号 */
    private final String dummyPasswordHash;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /**
     * 注册新用户。
     * 先预检用户名/邮箱是否已占用（给出明确 409），再散列密码并落库；
     * 并发下即使预检通过，数据库唯一约束仍会兜底（见 MyBatisPlusUserRepository）。
     */
    public User register(String username, String email, String password, String nickname) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw new BusinessException(ErrorCode.USERNAME_TAKEN, "Username is already taken");
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new BusinessException(ErrorCode.EMAIL_TAKEN, "Email is already taken");
        }
        Instant now = Instant.now();
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setNickname(nickname);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setStatus("ACTIVE");
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return userRepository.save(user);
    }

    /**
     * 登录校验：用户名存在 -> 密码匹配 -> 账户启用，任一失败抛对应业务异常。
     * 注意顺序：先验密码再查状态，避免向未通过密码校验者泄露账户状态。
     */
    public User authenticate(String username, String password) {
        Optional<User> found = userRepository.findByUsername(username);
        if (found.isEmpty()) {
            // 用户不存在时也执行一次 BCrypt 比对，使两种失败的耗时接近，不泄露账号是否存在
            passwordEncoder.matches(password, dummyPasswordHash);
            throw invalidCredentials();
        }
        User user = found.get();
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw invalidCredentials();
        }
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED, "Account is disabled");
        }
        return user;
    }

    /** 按 id 查用户；Token 有效但用户已被删除时视为认证失败（401） */
    public User getById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "Authentication required"));
    }

    /**
     * 部分更新资料：email / nickname 至少提供一项（null 表示不改）。
     * 改邮箱时检查是否被“其他用户”占用；改为自己已有的邮箱不算冲突。
     */
    public User updateProfile(Long userId, String email, String nickname) {
        if (email == null && nickname == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "At least one of email or nickname must be provided");
        }
        User user = getById(userId);
        if (email != null) {
            Optional<User> owner = userRepository.findByEmail(email);
            if (owner.isPresent() && !owner.get().getId().equals(userId)) {
                throw new BusinessException(ErrorCode.EMAIL_TAKEN, "Email is already taken");
            }
            user.setEmail(email);
        }
        if (nickname != null) {
            user.setNickname(nickname);
        }
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    /**
     * 修改密码：先验当前密码，再要求新密码与旧密码不同，最后重新散列落库。
     * 已知限制：不会撤销该用户已签发的其他 Token（单 Access Token 方案的取舍）。
     */
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = getById(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD, "Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "New password must be different from current password");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    /** 统一构造“用户名或密码错误”，两种失败场景共用同一提示 */
    private BusinessException invalidCredentials() {
        return new BusinessException(ErrorCode.INVALID_CREDENTIALS, "Invalid username or password");
    }
}
