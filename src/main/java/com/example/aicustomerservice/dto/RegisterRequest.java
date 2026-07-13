package com.example.aicustomerservice.dto;

public record RegisterRequest(
        String username,
        String password,
        String nickname
) {
}
