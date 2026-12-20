package com.zzyl.backend2.auth.controller;

import com.zzyl.backend2.auth.BearerTokens;
import com.zzyl.backend2.auth.LoginResponse;
import com.zzyl.backend2.auth.TokenAuthService;
import com.zzyl.backend2.auth.TokenProperties;
import com.zzyl.backend2.common.ErrorResponse;
import com.zzyl.backend2.user.model.LoginRequest;
import com.zzyl.backend2.user.model.RegisterRequest;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.model.UserResponse;
import com.zzyl.backend2.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册、登录、退出登录（路径前缀 /api/auth）。
 * <p>
 * 职责边界：Controller 只做参数接收与响应组装；
 * 用户校验/密码散列在 {@link UserService}，Token 签发/撤销在 {@link TokenAuthService}。
 * 本项目不使用 Cookie/Session，登录态完全由客户端保存的 Bearer Token 表达。
 */
@Tag(name = "认证", description = "注册、登录与退出登录")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserService userService;
    private final TokenAuthService tokenAuthService;
    private final TokenProperties tokenProperties;

    public AuthController(UserService userService, TokenAuthService tokenAuthService,
                          TokenProperties tokenProperties) {
        this.userService = userService;
        this.tokenAuthService = tokenAuthService;
        this.tokenProperties = tokenProperties;
    }

    /** 注册：@Valid 触发 Bean Validation，失败由全局异常处理转成 400 + details */
    @Operation(summary = "注册", description = "创建新用户；用户名与邮箱唯一，密码只保存 BCrypt 散列")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "注册成功，返回 User 对象（不含密码散列）"),
            @ApiResponse(responseCode = "400", description = "参数校验失败（VALIDATION_ERROR）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "用户名或邮箱已被占用（USERNAME_TAKEN / EMAIL_TAKEN）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request.username(), request.email(), request.password(), request.nickname());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    /** 登录：先校验用户名密码，再签发 JWT；响应不设置任何 Cookie */
    @Operation(summary = "登录",
            description = "校验用户名密码并签发 HS256 JWT Access Token（默认 30 分钟有效）；"
                    + "Token 通过 Authorization: Bearer 传递，响应不设置 Cookie")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "登录成功，返回 accessToken / tokenType / expiresIn / user"),
            @ApiResponse(responseCode = "400", description = "参数校验失败（VALIDATION_ERROR）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401",
                    description = "用户名不存在或密码错误（INVALID_CREDENTIALS）；账户被禁用（ACCOUNT_DISABLED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userService.authenticate(request.username(), request.password());
        TokenAuthService.IssuedToken issued = tokenAuthService.issue(user.getId());
        log.debug("User '{}' logged in", user.getUsername());
        return ResponseEntity.ok(new LoginResponse(
                issued.value(), "Bearer", tokenProperties.getTtl().toSeconds(), UserResponse.from(user)));
    }

    /** 退出登录：幂等设计，带不带 Token 都返回 204；带有效 Token 时将其撤销 */
    @Operation(summary = "退出登录",
            description = "若携带有效 Bearer Token，将其 jti 加入撤销名单使其立即失效；幂等，始终返回 204。"
                    + "文档标记为需认证以便 Swagger UI 携带当前 Token；实际不带 Token 调用也返回 204")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "已退出（无响应体）")
    })
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String token = BearerTokens.extract(request);
        if (token != null) {
            tokenAuthService.revoke(token);
        }
        return ResponseEntity.noContent().build();
    }
}
