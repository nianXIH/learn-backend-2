package com.zzyl.backend2.todo.model;

import java.time.Instant;

/** Todo 响应 DTO：实体到对外结构的统一转换，字段与前端/Apifox 断言保持一致 */
public record TodoResponse(
        Long id,
        Long userId,
        String title,
        String content,
        boolean completed,
        Instant createdAt,
        Instant updatedAt
) {

    /** 实体 -> 响应 DTO 的唯一转换入口 */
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
