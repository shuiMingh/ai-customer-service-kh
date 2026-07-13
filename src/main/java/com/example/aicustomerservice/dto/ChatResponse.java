package com.example.aicustomerservice.dto;

import com.example.aicustomerservice.knowledge.dto.KnowledgeSource;

import java.util.List;

public record ChatResponse(
        String sessionId,
        String model,
        String answer,
        List<ChatMessage> messages,
        List<KnowledgeSource> sources
) {
}
