package com.example.aicustomerservice.dto;

public record PaymentToolResult(
        String toolName,
        String action,
        boolean success,
        Object data,
        String message
) {
}
