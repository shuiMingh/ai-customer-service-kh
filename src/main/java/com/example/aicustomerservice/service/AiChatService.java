package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiChatService {

    private final WebClient aiWebClient;
    private final PromptService promptService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiChatService(WebClient aiWebClient, PromptService promptService) {
        this.aiWebClient = aiWebClient;
        this.promptService = promptService;
    }

    public String chat(String model, List<ChatMessage> messages) {
        return chatWithSystemPrompt(model, promptService.buildSystemMessage().content(), messages);
    }

    public String chatWithSystemPrompt(String model, String systemPrompt, List<ChatMessage> messages) {
        String json = aiWebClient.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(buildRequestBody(model, systemPrompt, messages, false))
                .retrieve()
                .bodyToMono(String.class)
                .block();

        return extractAnswer(json);
    }

    public Flux<String> streamChat(String model, List<ChatMessage> messages) {
        return streamChatWithSystemPrompt(model, promptService.buildSystemMessage().content(), messages);
    }

    public Flux<String> streamChatWithSystemPrompt(String model, String systemPrompt, List<ChatMessage> messages) {
        return aiWebClient.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(buildRequestBody(model, systemPrompt, messages, true))
                .retrieve()
                .bodyToFlux(String.class)
                .map(String::trim)
                .takeUntil(data -> data.equals("[DONE]"))
                .filter(data -> !data.equals("[DONE]"))
                .map(this::extractStreamContent)
                .filter(content -> content != null && !content.isBlank());
    }

    private Map<String, Object> buildRequestBody(
            String model,
            String systemPrompt,
            List<ChatMessage> messages,
            boolean stream
    ) {
        return new LinkedHashMap<>(Map.of(
                "model", model,
                "messages", buildModelMessages(systemPrompt, messages),
                "stream", stream,
                "temperature", 0.3
        ));
    }

    private List<Map<String, String>> buildModelMessages(String systemPrompt, List<ChatMessage> messages) {
        List<ChatMessage> mergedMessages = new ArrayList<>();
        mergedMessages.add(new ChatMessage("system", systemPrompt));
        mergedMessages.addAll(messages);

        return mergedMessages.stream()
                .map(message -> Map.of(
                        "role", message.role(),
                        "content", message.content()
                ))
                .toList();
    }

    private String extractAnswer(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            return root.path("choices")
                    .get(0)
                    .path("message")
                    .path("content")
                    .asText();
        } catch (Exception e) {
            throw new RuntimeException("解析 AI 返回结果失败: " + json, e);
        }
    }

    private String extractStreamContent(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            return root.path("choices")
                    .get(0)
                    .path("delta")
                    .path("content")
                    .asText();
        } catch (Exception e) {
            return "";
        }
    }
}
