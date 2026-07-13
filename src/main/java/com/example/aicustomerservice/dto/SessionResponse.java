package com.example.aicustomerservice.dto;

import java.util.List;

public record SessionResponse(
        String sessionId,
        String model,
        List<ChatMessage> messages
) {
}
