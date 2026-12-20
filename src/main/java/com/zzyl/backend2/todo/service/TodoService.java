package com.zzyl.backend2.todo.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.TodoRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Todo 业务逻辑：增删改查 + 部分更新规则。
 * <p>
 * 数据隔离核心：所有方法都以 userId（来自 Token，不是客户端传参）为条件，
 * 查询/更新/删除都带 userId 过滤，别人的 Todo 一律表现为“不存在”（404）。
 */
@Service
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    /** 创建 Todo：归属当前用户，初始未完成，创建/更新时间取同一时刻 */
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

    /** 当前用户的全部 Todo（按 id 升序，由 Repository 保证） */
    public List<Todo> findAll(Long userId) {
        return todoRepository.findByUserId(userId);
    }

    /** 查详情：id + userId 双条件，不存在或不属于当前用户统一 404 */
    public Todo findById(Long userId, Long id) {
        return todoRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TODO_NOT_FOUND, "Todo " + id + " not found"));
    }

    /**
     * 部分更新：title / content / completed 至少提供一项，null 表示不改；
     * title 若提供则不得为空白。先按 id + userId 查出归属再改，防止越权。
     */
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

    /** 删除：带 userId 条件，影响行数为 0 说明不存在或不属于当前用户，统一 404 */
    public void delete(Long userId, Long id) {
        if (!todoRepository.deleteByIdAndUserId(id, userId)) {
            throw new BusinessException(ErrorCode.TODO_NOT_FOUND, "Todo " + id + " not found");
        }
    }
}
