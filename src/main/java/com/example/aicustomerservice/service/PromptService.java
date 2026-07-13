package com.example.aicustomerservice.service;

import com.example.aicustomerservice.config.AiProperties;
import com.example.aicustomerservice.dto.ChatMessage;
import org.springframework.stereotype.Service;

@Service
public class PromptService {

    private final AiProperties aiProperties;

    public PromptService(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
    }

    public ChatMessage buildSystemMessage() {
        return new ChatMessage("system", aiProperties.getSystemPrompt());
    }
}
