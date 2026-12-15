package com.pulsesocial.controller;

import com.pulsesocial.dto.AuthDtos.AuthResponse;
import com.pulsesocial.dto.AuthDtos.LoginRequest;
import com.pulsesocial.dto.AuthDtos.RegisterRequest;
import com.pulsesocial.dto.UserSummary;
import com.pulsesocial.model.User;
import com.pulsesocial.security.CurrentUserAccessor;
import com.pulsesocial.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final CurrentUserAccessor currentUserAccessor;

    public AuthController(UserService userService, CurrentUserAccessor currentUserAccessor) {
        this.userService = userService;
        this.currentUserAccessor = currentUserAccessor;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserSummary> me() {
        User currentUser = currentUserAccessor.requireCurrentUser();
        return ResponseEntity.ok(userService.toUserSummary(currentUser, currentUser.getId()));
    }
}
