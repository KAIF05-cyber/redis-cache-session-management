package com.kaif.rediscache.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMillis
) {
}
