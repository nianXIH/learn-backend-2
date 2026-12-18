package com.zzyl.backend2.auth.controller;

import com.zzyl.backend2.auth.BearerTokens;
import com.zzyl.backend2.auth.LoginResponse;
import com.zzyl.backend2.auth.TokenAuthService;
import com.zzyl.backend2.auth.TokenProperties;
import com.zzyl.backend2.user.model.LoginRequest;
import com.zzyl.backend2.user.model.RegisterRequest;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.model.UserResponse;
import com.zzyl.backend2.user.service.UserService;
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

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request.username(), request.email(), request.password(), request.nickname());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userService.authenticate(request.username(), request.password());
        TokenAuthService.IssuedToken issued = tokenAuthService.issue(user.getId());
        log.debug("User '{}' logged in", user.getUsername());
        return ResponseEntity.ok(new LoginResponse(
                issued.value(), "Bearer", tokenProperties.getTtl().toSeconds(), UserResponse.from(user)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String token = BearerTokens.extract(request);
        if (token != null) {
            tokenAuthService.revoke(token);
        }
        return ResponseEntity.noContent().build();
    }
}
