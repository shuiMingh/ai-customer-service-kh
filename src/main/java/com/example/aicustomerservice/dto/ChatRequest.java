package com.example.aicustomerservice.dto;

import java.util.List;

public record ChatRequest(
        String sessionId,
        String model,
        List<ChatMessage> messages
) {
}
