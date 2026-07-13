package com.example.aicustomerservice.dto;

public record ToolDecision(
        boolean needTool,
        String toolName,
        String reason,
        ProductToolRequest toolRequest
) {
}
