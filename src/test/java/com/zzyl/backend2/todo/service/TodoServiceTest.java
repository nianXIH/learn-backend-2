package com.zzyl.backend2.todo.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.TodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TodoService 单元测试：Mockito 模拟仓储，不连数据库，
 * 专注业务规则：默认值、用户范围、部分更新、空字段/空白标题校验、404 分支。
 */
class TodoServiceTest {

    private TodoRepository todoRepository;
    private TodoService todoService;

    @BeforeEach
    void setUp() {
        todoRepository = mock(TodoRepository.class);
        todoService = new TodoService(todoRepository);
    }

    /** 构造一条“已存在”的 Todo，供查询/更新/删除用例复用 */
    private Todo existingTodo(Long id, Long userId) {
        Todo todo = new Todo();
        todo.setId(id);
        todo.setUserId(userId);
        todo.setTitle("existing");
        todo.setContent("content");
        todo.setCompleted(false);
        todo.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        todo.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return todo;
    }

    @Test
    void createAssignsUserAndDefaults() {
        when(todoRepository.save(any(Todo.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Todo created = todoService.create(7L, "Buy milk", "2 liters");

        assertEquals(7L, created.getUserId());
        assertEquals("Buy milk", created.getTitle());
        assertEquals("2 liters", created.getContent());
        assertFalse(created.isCompleted());
        assertNotNull(created.getCreatedAt());
        assertNotNull(created.getUpdatedAt());
        verify(todoRepository).save(any(Todo.class));
    }

    @Test
    void findAllIsScopedToUser() {
        List<Todo> todos = List.of(existingTodo(1L, 7L));
        when(todoRepository.findByUserId(7L)).thenReturn(todos);

        assertEquals(todos, todoService.findAll(7L));
        verify(todoRepository).findByUserId(7L);
    }

    @Test
    void findByIdReturnsUsersTodo() {
        Todo todo = existingTodo(5L, 7L);
        when(todoRepository.findByIdAndUserId(5L, 7L)).thenReturn(Optional.of(todo));

        assertEquals(todo, todoService.findById(7L, 5L));
    }

    @Test
    void findByIdMissingTodoThrowsNotFound() {
        when(todoRepository.findByIdAndUserId(5L, 7L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.findById(7L, 5L));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
        assertEquals("Todo 5 not found", ex.getMessage());
    }

    @Test
    void updateChangesProvidedFields() {
        Todo todo = existingTodo(5L, 7L);
        when(todoRepository.findByIdAndUserId(5L, 7L)).thenReturn(Optional.of(todo));
        when(todoRepository.save(any(Todo.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Todo updated = todoService.update(7L, 5L, "new title", null, true);

        assertEquals("new title", updated.getTitle());
        assertEquals("content", updated.getContent());
        assertTrue(updated.isCompleted());
        assertNotEquals(Instant.parse("2026-01-01T00:00:00Z"), updated.getUpdatedAt());
        verify(todoRepository).save(todo);
    }

    @Test
    void updateWithNoFieldsThrowsValidationError() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(7L, 5L, null, null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateWithBlankTitleThrowsValidationError() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(7L, 5L, "   ", null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateMissingTodoThrowsNotFound() {
        when(todoRepository.findByIdAndUserId(5L, 7L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(7L, 5L, "x", null, null));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void deleteRemovesUsersTodo() {
        when(todoRepository.deleteByIdAndUserId(5L, 7L)).thenReturn(true);

        todoService.delete(7L, 5L);

        verify(todoRepository).deleteByIdAndUserId(5L, 7L);
    }

    @Test
    void deleteMissingTodoThrowsNotFound() {
        when(todoRepository.deleteByIdAndUserId(5L, 7L)).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.delete(7L, 5L));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }
}
