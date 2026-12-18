package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;

import java.util.List;
import java.util.Optional;

public interface TodoRepository {

    /** id 为 null 时创建并分配新 id，否则覆盖已有记录 */
    Todo save(Todo todo);

    Optional<Todo> findById(Long id);

    List<Todo> findAll();

    boolean deleteById(Long id);
}
