package com.example.aicustomerservice.knowledge.dto;

public record KnowledgeUploadResponse(
        Long documentId,
        Long fileId,
        String knowledgeType,
        Long userId,
        String category,
        String fileName,
        String fileType,
        int chunkCount,
        String message
) {
}
