package com.example.aicustomerservice.dto;

public record OrderToolResult(
        String toolName,
        String action,
        boolean success,
        Object data,
        String message
) {
}
