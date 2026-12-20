package com.zzyl.backend2.todo.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzyl.backend2.todo.mapper.TodoMapper;
import com.zzyl.backend2.todo.model.Todo;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * TodoRepository 的 MyBatis-Plus 实现。
 * <p>
 * 用 LambdaQueryWrapper 以类型安全的方式拼条件（方法引用即列名），
 * 所有查询/删除都附加 userId 条件，实现用户间数据隔离。
 */
@Repository
public class MyBatisPlusTodoRepository implements TodoRepository {

    private final TodoMapper todoMapper;

    public MyBatisPlusTodoRepository(TodoMapper todoMapper) {
        this.todoMapper = todoMapper;
    }

    /** 无 id 视为新建（insert 后 MyBatis-Plus 回填自增 id），有 id 视为更新 */
    @Override
    public Todo save(Todo todo) {
        if (todo.getId() == null) {
            todoMapper.insert(todo);
        } else {
            todoMapper.updateById(todo);
        }
        return todo;
    }

    /** WHERE id = ? AND user_id = ?，查不到返回空 Optional */
    @Override
    public Optional<Todo> findByIdAndUserId(Long id, Long userId) {
        return Optional.ofNullable(todoMapper.selectOne(new LambdaQueryWrapper<Todo>()
                .eq(Todo::getId, id)
                .eq(Todo::getUserId, userId)));
    }

    /** WHERE user_id = ? ORDER BY id ASC */
    @Override
    public List<Todo> findByUserId(Long userId) {
        return todoMapper.selectList(new LambdaQueryWrapper<Todo>()
                .eq(Todo::getUserId, userId)
                .orderByAsc(Todo::getId));
    }

    /** DELETE ... WHERE id = ? AND user_id = ?；影响行数 > 0 才算删除成功 */
    @Override
    public boolean deleteByIdAndUserId(Long id, Long userId) {
        return todoMapper.delete(new LambdaQueryWrapper<Todo>()
                .eq(Todo::getId, id)
                .eq(Todo::getUserId, userId)) > 0;
    }
}
