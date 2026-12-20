package com.zzyl.backend2.user.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.user.mapper.UserMapper;
import com.zzyl.backend2.user.model.User;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * UserRepository 的 MyBatis-Plus 实现：把接口方法翻译成 Mapper 调用。
 * <p>
 * 关键职责：把数据库唯一约束冲突（DuplicateKeyException）翻译成业务错误码，
 * 使并发注册/改邮箱时仍返回明确的 409，而不是笼统的 500。
 */
@Repository
public class MyBatisPlusUserRepository implements UserRepository {

    private final UserMapper userMapper;

    public MyBatisPlusUserRepository(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public Optional<User> findById(Long id) {
        return Optional.ofNullable(userMapper.selectById(id));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return Optional.ofNullable(userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username)));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return Optional.ofNullable(userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getEmail, email)));
    }

    /** 保存用户；捕获唯一约束冲突并翻译为 USERNAME_TAKEN / EMAIL_TAKEN */
    @Override
    public User save(User user) {
        try {
            if (user.getId() == null) {
                userMapper.insert(user);
            } else {
                userMapper.updateById(user);
            }
        } catch (DuplicateKeyException ex) {
            throw translateDuplicateKey(ex);
        }
        return user;
    }

    /**
     * 根据异常消息中的约束名判断冲突字段。
     * 约束名与 V1__init_schema.sql 中的 uk_users_username / uk_users_email 对应；
     * 无法识别时兜底为 USER_ALREADY_EXISTS。
     */
    private BusinessException translateDuplicateKey(DuplicateKeyException ex) {
        String message = ex.getMessage() == null ? "" : ex.getMessage();
        if (message.contains("uk_users_username")) {
            return new BusinessException(ErrorCode.USERNAME_TAKEN, "Username is already taken");
        }
        if (message.contains("uk_users_email")) {
            return new BusinessException(ErrorCode.EMAIL_TAKEN, "Email is already taken");
        }
        return new BusinessException(ErrorCode.USER_ALREADY_EXISTS, "User already exists");
    }
}
