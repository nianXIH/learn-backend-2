package com.zzyl.backend2.todo.model;

import jakarta.validation.constraints.Size;

/**
 * 更新 Todo 请求体（PATCH 语义）：三个字段都可选，null 表示不修改；
 * “至少提供一项”与“title 非空白”的业务规则在 TodoService.update 中检查。
 * completed 用包装类型 Boolean，才能区分“未提供”和“显式设为 false”。
 */
public record TodoUpdateRequest(
        @Size(max = 100, message = "title must be at most 100 characters")
        String title,
        @Size(max = 1000, message = "content must be at most 1000 characters")
        String content,
        Boolean completed
) {
}
