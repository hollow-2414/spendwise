package com.spendwise.identity.controller;

import com.spendwise.identity.dto.request.LoginRequest;
import com.spendwise.identity.dto.request.RefreshRequest;
import com.spendwise.identity.dto.request.RegisterRequest;
import com.spendwise.identity.dto.response.AuthResponse;
import com.spendwise.identity.dto.response.UserResponse;
import com.spendwise.identity.service.AuthService;
import com.spendwise.identity.service.RefreshTokenService;
import com.spendwise.identity.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(
            @Valid @RequestBody RegisterRequest request
    ) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request
    ) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(
            @Valid @RequestBody RefreshRequest request
    ) {
        return refreshTokenService.rotateRefreshToken(
                request.refreshToken()
        );
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        refreshTokenService.revokeRefreshToken(request.refreshToken());
    }
}