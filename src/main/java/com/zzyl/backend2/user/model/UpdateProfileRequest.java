package com.zzyl.backend2.user.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 修改资料请求体（PATCH 语义）：两个字段都可选，null 表示不修改；
 * “至少提供一项”的业务规则在 UserService.updateProfile 中检查。
 * email 若提供则必须合法且非空白（用 Pattern 而非 @NotBlank，以允许 null）。
 */
public record UpdateProfileRequest(
        @Email(message = "email must be a valid email address")
        @Size(max = 100, message = "email must be at most 100 characters")
        @Pattern(regexp = ".*\\S.*", message = "email must not be blank")
        String email,
        @Size(max = 50, message = "nickname must be at most 50 characters")
        String nickname
) {
}
