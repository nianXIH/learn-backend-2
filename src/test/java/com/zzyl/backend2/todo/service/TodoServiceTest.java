package com.zzyl.backend2.todo.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.InMemoryTodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TodoServiceTest {

    private TodoService todoService;

    @BeforeEach
    void setUp() {
        todoService = new TodoService(new InMemoryTodoRepository());
    }

    @Test
    void createAssignsIdAndDefaults() {
        Todo todo = todoService.create("Buy milk", "2 liters");
        assertNotNull(todo.getId());
        assertEquals("Buy milk", todo.getTitle());
        assertEquals("2 liters", todo.getContent());
        assertFalse(todo.isCompleted());
        assertNotNull(todo.getCreatedAt());
        assertNotNull(todo.getUpdatedAt());
    }

    @Test
    void findAllReturnsAllTodos() {
        todoService.create("a", null);
        todoService.create("b", null);
        List<Todo> todos = todoService.findAll();
        assertEquals(2, todos.size());
    }

    @Test
    void findByIdReturnsTodo() {
        Todo created = todoService.create("title", null);
        Todo found = todoService.findById(created.getId());
        assertEquals(created.getId(), found.getId());
        assertEquals("title", found.getTitle());
    }

    @Test
    void findByIdThrowsNotFound() {
        BusinessException ex = assertThrows(BusinessException.class, () -> todoService.findById(999L));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void updateChangesProvidedFieldsOnly() {
        Todo created = todoService.create("old", "old content");
        Todo updated = todoService.update(created.getId(), "new", null, true);
        assertEquals("new", updated.getTitle());
        assertEquals("old content", updated.getContent());
        assertTrue(updated.isCompleted());
        assertEquals(created.getCreatedAt(), updated.getCreatedAt());
        assertNotNull(updated.getUpdatedAt());
    }

    @Test
    void updateWithNoFieldsThrowsValidationError() {
        Todo created = todoService.create("t", null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(created.getId(), null, null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateWithBlankTitleThrowsValidationError() {
        Todo created = todoService.create("t", null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(created.getId(), "   ", null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateMissingTodoThrowsNotFound() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(999L, "x", null, null));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void deleteRemovesTodo() {
        Todo created = todoService.create("t", null);
        todoService.delete(created.getId());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.findById(created.getId()));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void deleteMissingTodoThrowsNotFound() {
        BusinessException ex = assertThrows(BusinessException.class, () -> todoService.delete(999L));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }
}
