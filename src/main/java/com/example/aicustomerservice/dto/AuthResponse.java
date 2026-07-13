package com.example.aicustomerservice.dto;

public record AuthResponse(
        Long userId,
        String username,
        String nickname,
        String token
) {
}
