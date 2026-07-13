package com.example.aicustomerservice.dto;

public record KnowledgeToolResult(
        String toolName,
        String action,
        boolean success,
        Object data,
        String message
) {
}
