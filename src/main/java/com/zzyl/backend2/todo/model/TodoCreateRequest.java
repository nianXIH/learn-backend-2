package com.zzyl.backend2.todo.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 创建 Todo 请求体：title 必填，content 可选；刻意不含 userId，归属由 Token 决定 */
public record TodoCreateRequest(
        @NotBlank(message = "title must not be blank")
        @Size(max = 100, message = "title must be at most 100 characters")
        String title,
        @Size(max = 1000, message = "content must be at most 1000 characters")
        String content
) {
}
