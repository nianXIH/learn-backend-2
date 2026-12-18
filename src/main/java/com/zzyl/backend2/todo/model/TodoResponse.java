package com.zzyl.backend2.todo.model;

import java.time.Instant;

public record TodoResponse(
        Long id,
        Long userId,
        String title,
        String content,
        boolean completed,
        Instant createdAt,
        Instant updatedAt
) {

    public static TodoResponse from(Todo todo) {
        return new TodoResponse(
                todo.getId(),
                todo.getUserId(),
                todo.getTitle(),
                todo.getContent(),
                todo.isCompleted(),
                todo.getCreatedAt(),
                todo.getUpdatedAt()
        );
    }
}
