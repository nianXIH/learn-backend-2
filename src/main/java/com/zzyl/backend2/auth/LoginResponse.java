package com.zzyl.backend2.auth;

import com.zzyl.backend2.user.model.UserResponse;

public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
