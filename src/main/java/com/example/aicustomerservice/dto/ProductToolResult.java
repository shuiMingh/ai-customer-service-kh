package com.example.aicustomerservice.dto;

public record ProductToolResult(
        String toolName,
        String action,
        boolean success,
        Object data,
        String summary
) {
}
