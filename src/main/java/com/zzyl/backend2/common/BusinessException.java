package com.zzyl.backend2.common;

/**
 * 业务异常：Service / Repository 在违反业务规则时抛出。
 * <p>
 * 携带 {@link ErrorCode}（决定 HTTP 状态码与响应 code）和面向客户端的 message；
 * 由 {@link GlobalExceptionHandler} 统一捕获并转成标准错误响应，
 * 因此业务代码不需要自己拼装 ResponseEntity 错误体。
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
