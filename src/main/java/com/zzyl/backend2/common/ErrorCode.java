package com.zzyl.backend2.common;

import org.springframework.http.HttpStatus;

/**
 * 统一业务错误码：每个枚举值绑定一个 HTTP 状态码。
 * 响应体中的 code 字段即枚举名（如 VALIDATION_ERROR），前端据此做提示与分支处理。
 * 新增错误时在这里加枚举，并在 GlobalExceptionHandler / Service 中抛出对应 BusinessException。
 */
public enum ErrorCode {

    /** 参数校验失败（Bean Validation 或业务规则），400 */
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    /** 请求体不可读 / 路径参数类型错误，400 */
    INVALID_REQUEST(HttpStatus.BAD_REQUEST),
    /** 修改密码时当前密码不正确，400 */
    INVALID_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST),
    /** 未登录或 Token 无效/过期/已撤销，401 */
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    /** 用户名不存在或密码错误（不区分两者，避免泄露账号是否存在），401 */
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    /** 账户被禁用（status != ACTIVE），401 */
    ACCOUNT_DISABLED(HttpStatus.UNAUTHORIZED),
    /** 静态资源或路径不存在，404 */
    NOT_FOUND(HttpStatus.NOT_FOUND),
    /** Todo 不存在或不属于当前用户（统一 404，不泄露他人数据是否存在），404 */
    TODO_NOT_FOUND(HttpStatus.NOT_FOUND),
    /** 用户名已被占用（应用层预检或数据库唯一约束），409 */
    USERNAME_TAKEN(HttpStatus.CONFLICT),
    /** 邮箱已被占用，409 */
    EMAIL_TAKEN(HttpStatus.CONFLICT),
    /** 其他唯一约束冲突的兜底错误码，409 */
    USER_ALREADY_EXISTS(HttpStatus.CONFLICT),
    /** 未预期异常（如数据库不可用），500；不向客户端泄露内部细节 */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
