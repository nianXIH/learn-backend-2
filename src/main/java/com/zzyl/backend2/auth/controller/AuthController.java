package com.zzyl.backend2.auth.controller;

import com.zzyl.backend2.auth.AuthCookies;
import com.zzyl.backend2.auth.SessionAuthService;
import com.zzyl.backend2.auth.SessionProperties;
import com.zzyl.backend2.user.model.LoginRequest;
import com.zzyl.backend2.user.model.RegisterRequest;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.model.UserResponse;
import com.zzyl.backend2.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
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
    private final SessionAuthService sessionAuthService;
    private final SessionProperties sessionProperties;

    public AuthController(UserService userService, SessionAuthService sessionAuthService,
                          SessionProperties sessionProperties) {
        this.userService = userService;
        this.sessionAuthService = sessionAuthService;
        this.sessionProperties = sessionProperties;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request.username(), request.email(), request.password(), request.nickname());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest) {
        User user = userService.authenticate(request.username(), request.password());
        String previousSessionId = AuthCookies.extract(httpRequest, sessionProperties.getCookieName());
        String sessionId = sessionAuthService.renewSession(previousSessionId, user.getId());
        ResponseCookie cookie = AuthCookies.create(
                sessionProperties.getCookieName(), sessionId,
                sessionProperties.getTtl(), sessionProperties.isCookieSecure());
        log.debug("User '{}' logged in", user.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(UserResponse.from(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String sessionId = AuthCookies.extract(request, sessionProperties.getCookieName());
        if (sessionId != null) {
            sessionAuthService.destroy(sessionId);
        }
        ResponseCookie expired = AuthCookies.expired(
                sessionProperties.getCookieName(), sessionProperties.isCookieSecure());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expired.toString())
                .build();
    }
}
