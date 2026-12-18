package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;

import java.util.List;
import java.util.Optional;

public interface TodoRepository {

    Todo save(Todo todo);

    Optional<Todo> findByIdAndUserId(Long id, Long userId);

    List<Todo> findByUserId(Long userId);

    boolean deleteByIdAndUserId(Long id, Long userId);
}
