package com.example.aicustomerservice.dto;

public record CheckoutToolResult(
        String toolName,
        String action,
        boolean success,
        Object data,
        String message
) {
}
