package com.zzyl.backend2.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzyl.backend2.user.model.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * users 表的 MyBatis-Plus Mapper。
 * 继承 BaseMapper 即获得单表 CRUD（selectById / insert / updateById / selectOne 等），
 * 无需手写 SQL；复杂条件用 LambdaQueryWrapper 在 Repository 中拼装。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
