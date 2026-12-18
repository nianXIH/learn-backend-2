package com.zzyl.backend2.todo.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.TodoRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    public Todo create(Long userId, String title, String content) {
        Instant now = Instant.now();
        Todo todo = new Todo();
        todo.setUserId(userId);
        todo.setTitle(title);
        todo.setContent(content);
        todo.setCompleted(false);
        todo.setCreatedAt(now);
        todo.setUpdatedAt(now);
        return todoRepository.save(todo);
    }

    public List<Todo> findAll(Long userId) {
        return todoRepository.findByUserId(userId);
    }

    public Todo findById(Long userId, Long id) {
        return todoRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TODO_NOT_FOUND, "Todo " + id + " not found"));
    }

    public Todo update(Long userId, Long id, String title, String content, Boolean completed) {
        if (title == null && content == null && completed == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "At least one of title, content, completed must be provided");
        }
        if (title != null && title.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "title must not be blank");
        }
        Todo todo = findById(userId, id);
        if (title != null) {
            todo.setTitle(title);
        }
        if (content != null) {
            todo.setContent(content);
        }
        if (completed != null) {
            todo.setCompleted(completed);
        }
        todo.setUpdatedAt(Instant.now());
        return todoRepository.save(todo);
    }

    public void delete(Long userId, Long id) {
        if (!todoRepository.deleteByIdAndUserId(id, userId)) {
            throw new BusinessException(ErrorCode.TODO_NOT_FOUND, "Todo " + id + " not found");
        }
    }
}
