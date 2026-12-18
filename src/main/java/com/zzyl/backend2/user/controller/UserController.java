package com.zzyl.backend2.user.controller;

import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.ChangePasswordRequest;
import com.zzyl.backend2.user.model.UpdateProfileRequest;
import com.zzyl.backend2.user.model.UserResponse;
import com.zzyl.backend2.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public UserResponse getMe(CurrentUser currentUser) {
        return UserResponse.from(userService.getById(currentUser.id()));
    }

    @PatchMapping
    public UserResponse updateProfile(CurrentUser currentUser, @Valid @RequestBody UpdateProfileRequest request) {
        return UserResponse.from(userService.updateProfile(currentUser.id(), request.email(), request.nickname()));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(CurrentUser currentUser,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(currentUser.id(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
