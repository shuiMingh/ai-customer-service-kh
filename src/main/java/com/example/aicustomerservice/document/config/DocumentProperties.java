package com.example.aicustomerservice.document.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "document")
public record DocumentProperties(
        String uploadDir,
        String tempDir,
        int maxFileSizeMb,
        TextDetection textDetection,
        Ocr ocr,
        Temporary temporary,
        Async async
) {
    public record TextDetection(int minEffectiveCharsPerPage) {
    }

    public record Ocr(
            boolean enabled,
            String dataPath,
            String languages,
            double minConfidence,
            int renderDpi
    ) {
    }

    public record Temporary(int ttlMinutes) {
    }

    public record Async(
            int corePoolSize,
            int maxPoolSize,
            int queueCapacity,
            String threadNamePrefix
    ) {
    }
}
