package com.example.aicustomerservice.service;

import com.example.aicustomerservice.config.AiProperties;
import com.example.aicustomerservice.dto.ModelOption;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Service
public class ModelService {

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ModelService(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
    }

    public String resolveModel(String requestedModel) {
        List<ModelOption> models = listModels();
        if (models.isEmpty()) {
            return aiProperties.getDefaultModel();
        }

        String model = requestedModel == null ? "" : requestedModel.trim();
        if (!model.isEmpty()) {
            boolean exists = models.stream().anyMatch(item -> item.id().equals(model));
            if (exists) {
                return model;
            }
        }

        return models.stream()
                .filter(ModelOption::defaultModel)
                .findFirst()
                .map(ModelOption::id)
                .orElse(models.get(0).id());
    }

    public List<ModelOption> listModels() {
        try {
            WebClient ollamaClient = WebClient.builder()
                    .baseUrl(resolveOllamaBaseUrl())
                    .build();

            String json = ollamaClient.get()
                    .uri("/api/tags")
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) {
                return fallbackModels();
            }

            JsonNode root = objectMapper.readTree(json);
            JsonNode modelsNode = root.path("models");
            List<ModelOption> models = new ArrayList<>();
            for (JsonNode node : modelsNode) {
                String name = node.path("name").asText();
                String size = node.path("details").path("parameter_size").asText("");
                String family = node.path("details").path("family").asText("");
                String description = family.isBlank()
                        ? "Installed Ollama model"
                        : "Installed Ollama model, family: " + family + (size.isBlank() ? "" : ", size: " + size);
                models.add(new ModelOption(name, name, description, name.equals(aiProperties.getDefaultModel())));
            }

            return models.isEmpty() ? fallbackModels() : models;
        } catch (Exception e) {
            return fallbackModels();
        }
    }

    private List<ModelOption> fallbackModels() {
        List<ModelOption> models = new ArrayList<>();
        models.add(new ModelOption(
                aiProperties.getDefaultModel(),
                aiProperties.getDefaultModel(),
                "Fallback default model from configuration",
                true
        ));
        return models;
    }

    private String resolveOllamaBaseUrl() {
        String baseUrl = aiProperties.getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            return "http://localhost:11434";
        }

        URI uri = URI.create(baseUrl);
        if (uri.getPath() == null || uri.getPath().isBlank() || "/".equals(uri.getPath())) {
            return baseUrl;
        }

        String path = uri.getPath();
        int index = path.indexOf("/v1");
        if (index >= 0) {
            return baseUrl.substring(0, baseUrl.length() - (path.length() - index));
        }

        return baseUrl;
    }
}
