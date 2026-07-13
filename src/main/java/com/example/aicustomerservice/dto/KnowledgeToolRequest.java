package com.example.aicustomerservice.dto;

public record KnowledgeToolRequest(
        String action,
        String keyword,
        String category,
        String productName,
        Long userId
) {
}
