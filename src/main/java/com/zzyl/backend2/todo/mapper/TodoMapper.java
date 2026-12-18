package com.zzyl.backend2.todo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzyl.backend2.todo.model.Todo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TodoMapper extends BaseMapper<Todo> {
}
