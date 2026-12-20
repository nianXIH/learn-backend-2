package com.zzyl.backend2.user.controller;

import com.zzyl.backend2.common.ErrorResponse;
import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.ChangePasswordRequest;
import com.zzyl.backend2.user.model.UpdateProfileRequest;
import com.zzyl.backend2.user.model.UserResponse;
import com.zzyl.backend2.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前登录用户的资料与密码接口（路径前缀 /api/users/me，全部需登录）。
 * <p>
 * 路径中的 me 表示“操作自己”：用户 id 一律来自 CurrentUser（Token 解析），
 * 不接受客户端指定其他用户 id，因此不存在横向越权入口。
 */
@Tag(name = "用户", description = "当前登录用户的资料与密码（需登录）")
@RestController
@RequestMapping("/api/users/me")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** 查询当前用户公开信息（UserResponse 不含密码散列） */
    @Operation(summary = "查询当前用户", description = "返回当前 Bearer Token 对应的用户信息")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "成功，返回 User 对象"),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public UserResponse getMe(@Parameter(hidden = true) CurrentUser currentUser) {
        return UserResponse.from(userService.getById(currentUser.id()));
    }

    /** 部分更新资料：PATCH 语义，未提供的字段保持原值 */
    @Operation(summary = "修改当前用户资料", description = "可只提供 email 或 nickname 的任意子集，至少提供一项；邮箱唯一")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "成功，返回更新后的 User 对象"),
            @ApiResponse(responseCode = "400", description = "未提供任何字段或字段不合法（VALIDATION_ERROR）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "邮箱已被其他用户占用（EMAIL_TAKEN）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping
    public UserResponse updateProfile(@Parameter(hidden = true) CurrentUser currentUser,
                                      @Valid @RequestBody UpdateProfileRequest request) {
        return UserResponse.from(userService.updateProfile(currentUser.id(), request.email(), request.nickname()));
    }

    /** 修改密码：用 PUT（整体替换密码这一子资源），成功返回 204 无响应体 */
    @Operation(summary = "修改密码",
            description = "校验当前密码后更新为新密码，旧密码随即失效；已知限制：不会撤销该用户已签发的其他 Token")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "修改成功（无响应体）"),
            @ApiResponse(responseCode = "400",
                    description = "当前密码错误（INVALID_CURRENT_PASSWORD）；新密码不合法或与旧密码相同（VALIDATION_ERROR）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@Parameter(hidden = true) CurrentUser currentUser,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(currentUser.id(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
