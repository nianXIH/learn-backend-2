package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryTodoRepositoryTest {

    private InMemoryTodoRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTodoRepository();
    }

    private Todo newTodo(String title) {
        Todo todo = new Todo();
        todo.setTitle(title);
        todo.setCreatedAt(Instant.now());
        todo.setUpdatedAt(Instant.now());
        return todo;
    }

    @Test
    void saveAssignsIncrementingIds() {
        Todo first = repository.save(newTodo("first"));
        Todo second = repository.save(newTodo("second"));
        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertTrue(second.getId() > first.getId());
    }

    @Test
    void saveReturnsDefensiveCopy() {
        Todo saved = repository.save(newTodo("original"));
        saved.setTitle("mutated outside");
        Todo loaded = repository.findById(saved.getId()).orElseThrow();
        assertEquals("original", loaded.getTitle());
    }

    @Test
    void findAllReturnsSortedById() {
        repository.save(newTodo("a"));
        repository.save(newTodo("b"));
        List<Todo> all = repository.findAll();
        assertEquals(2, all.size());
        assertTrue(all.get(0).getId() < all.get(1).getId());
    }

    @Test
    void deleteByIdReturnsWhetherRemoved() {
        Todo saved = repository.save(newTodo("x"));
        assertTrue(repository.deleteById(saved.getId()));
        assertFalse(repository.deleteById(saved.getId()));
        assertTrue(repository.findById(saved.getId()).isEmpty());
    }
}
