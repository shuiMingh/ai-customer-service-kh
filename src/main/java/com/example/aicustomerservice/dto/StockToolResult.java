package com.example.aicustomerservice.dto;

public record StockToolResult(
        String toolName,
        String action,
        boolean success,
        Object data,
        String message
) {
}
