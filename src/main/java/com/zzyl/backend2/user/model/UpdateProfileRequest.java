package com.zzyl.backend2.user.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Email(message = "email must be a valid email address")
        @Size(max = 100, message = "email must be at most 100 characters")
        @Pattern(regexp = ".*\\S.*", message = "email must not be blank")
        String email,
        @Size(max = 50, message = "nickname must be at most 50 characters")
        String nickname
) {
}
