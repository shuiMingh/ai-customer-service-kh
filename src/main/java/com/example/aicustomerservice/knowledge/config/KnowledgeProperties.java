package com.example.aicustomerservice.knowledge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "knowledge")
public record KnowledgeProperties(
        String storagePath,
        String privateStoragePath,
        int searchTopK,
        String pgJdbcUrl,
        String pgUsername,
        String pgPassword,
        String pgSchema,
        String pgTable,
        int chunkSizeChars,
        int chunkOverlapChars,
        int candidateTopK,
        boolean rerankEnabled
) {
}
