package com.example.aicustomerservice.knowledge.dto;

import jakarta.validation.constraints.NotBlank;

public record KnowledgeSearchRequest(
        @NotBlank(message = "query must not be blank")
        String query,
        String category,
        Integer topK,
        Long userId
) {
}
