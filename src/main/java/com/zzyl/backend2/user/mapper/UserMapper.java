package com.zzyl.backend2.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzyl.backend2.user.model.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
