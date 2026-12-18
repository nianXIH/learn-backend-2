package com.zzyl.backend2.todo.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzyl.backend2.todo.mapper.TodoMapper;
import com.zzyl.backend2.todo.model.Todo;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class MyBatisPlusTodoRepository implements TodoRepository {

    private final TodoMapper todoMapper;

    public MyBatisPlusTodoRepository(TodoMapper todoMapper) {
        this.todoMapper = todoMapper;
    }

    @Override
    public Todo save(Todo todo) {
        if (todo.getId() == null) {
            todoMapper.insert(todo);
        } else {
            todoMapper.updateById(todo);
        }
        return todo;
    }

    @Override
    public Optional<Todo> findByIdAndUserId(Long id, Long userId) {
        return Optional.ofNullable(todoMapper.selectOne(new LambdaQueryWrapper<Todo>()
                .eq(Todo::getId, id)
                .eq(Todo::getUserId, userId)));
    }

    @Override
    public List<Todo> findByUserId(Long userId) {
        return todoMapper.selectList(new LambdaQueryWrapper<Todo>()
                .eq(Todo::getUserId, userId)
                .orderByAsc(Todo::getId));
    }

    @Override
    public boolean deleteByIdAndUserId(Long id, Long userId) {
        return todoMapper.delete(new LambdaQueryWrapper<Todo>()
                .eq(Todo::getId, id)
                .eq(Todo::getUserId, userId)) > 0;
    }
}
