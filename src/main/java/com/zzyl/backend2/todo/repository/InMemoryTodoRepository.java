package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class InMemoryTodoRepository implements TodoRepository {

    private final Map<Long, Todo> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Todo save(Todo todo) {
        Todo stored = todo.copy();
        if (stored.getId() == null) {
            stored.setId(sequence.incrementAndGet());
        }
        store.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<Todo> findById(Long id) {
        return Optional.ofNullable(store.get(id)).map(Todo::copy);
    }

    @Override
    public List<Todo> findAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(Todo::getId))
                .map(Todo::copy)
                .toList();
    }

    @Override
    public boolean deleteById(Long id) {
        return store.remove(id) != null;
    }

    public void clear() {
        store.clear();
    }
}
