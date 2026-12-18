package com.zzyl.backend2.user.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.user.mapper.UserMapper;
import com.zzyl.backend2.user.model.User;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.Optional;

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
