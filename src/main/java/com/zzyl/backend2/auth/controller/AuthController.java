package com.zzyl.backend2.auth.controller;

import com.zzyl.backend2.auth.AuthCookies;
import com.zzyl.backend2.auth.AuthProperties;
import com.zzyl.backend2.auth.SignedCookieAuthService;
import com.zzyl.backend2.user.model.LoginRequest;
import com.zzyl.backend2.user.model.RegisterRequest;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.model.UserResponse;
import com.zzyl.backend2.user.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserService userService;
    private final SignedCookieAuthService authService;
    private final AuthProperties authProperties;

    public AuthController(UserService userService, SignedCookieAuthService authService,
                          AuthProperties authProperties) {
        this.userService = userService;
        this.authService = authService;
        this.authProperties = authProperties;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request.username(), request.email(), request.password(), request.nickname());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userService.authenticate(request.username(), request.password());
        String credential = authService.issue(user.getId());
        ResponseCookie cookie = AuthCookies.create(
                authProperties.getCookieName(), credential,
                authProperties.getTtl(), authProperties.isCookieSecure());
        log.debug("User '{}' logged in", user.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(UserResponse.from(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        // 签名 Cookie 是无状态的：服务端没有会话可撤销，退出只能让浏览器清除 Cookie；
        // 旧 Cookie 在过期前仍可能被重放，这是该方案已知的撤销限制。
        ResponseCookie expired = AuthCookies.expired(
                authProperties.getCookieName(), authProperties.isCookieSecure());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expired.toString())
                .build();
    }
}
