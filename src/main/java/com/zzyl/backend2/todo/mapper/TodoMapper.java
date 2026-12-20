package com.zzyl.backend2.todo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzyl.backend2.todo.model.Todo;
import org.apache.ibatis.annotations.Mapper;

/**
 * todos 表的 MyBatis-Plus Mapper，继承 BaseMapper 获得单表 CRUD，无需手写 SQL。
 */
@Mapper
public interface TodoMapper extends BaseMapper<Todo> {
}
