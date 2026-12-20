package com.zzyl.backend2.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 统一错误响应体：{code, message, details?}。
 * <p>
 * details 只在参数校验失败时出现，逐项列出字段与原因；
 * {@code @JsonInclude(NON_NULL)} 保证其他错误不输出空的 details 字段。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, List<FieldError> details) {

    /** 构造不带字段明细的错误响应 */
    public static ErrorResponse of(ErrorCode code, String message) {
        return new ErrorResponse(code.name(), message, null);
    }

    /** 构造带字段明细的错误响应（校验失败场景） */
    public static ErrorResponse of(ErrorCode code, String message, List<FieldError> details) {
        return new ErrorResponse(code.name(), message, details);
    }

    /** 单个字段的校验错误：字段名 + 原因 */
    public record FieldError(String field, String message) {
    }
}
