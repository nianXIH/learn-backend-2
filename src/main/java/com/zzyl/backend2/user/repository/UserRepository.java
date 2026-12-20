package com.zzyl.backend2.user.repository;

import com.zzyl.backend2.user.model.User;

import java.util.Optional;

/**
 * 用户仓储接口（数据访问抽象）。
 * <p>
 * Service 只依赖本接口，不关心底层是 MyBatis-Plus 还是其他实现；
 * 测试中可以用 Mockito 替换实现来模拟数据库故障。当前唯一实现：MyBatisPlusUserRepository。
 */
public interface UserRepository {

    /** 按主键查询 */
    Optional<User> findById(Long id);

    /** 按用户名查询（登录与注册预检使用，数据库有唯一约束） */
    Optional<User> findByUsername(String username);

    /** 按邮箱查询（注册/改邮箱预检使用，数据库有唯一约束） */
    Optional<User> findByEmail(String email);

    /** 保存：id 为空则插入，否则更新；唯一约束冲突转成 BusinessException */
    User save(User user);
}
