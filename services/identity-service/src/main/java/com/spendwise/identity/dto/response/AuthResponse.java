package com.spendwise.identity.dto.response;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
