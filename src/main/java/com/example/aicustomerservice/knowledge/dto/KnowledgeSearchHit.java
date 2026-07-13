package com.example.aicustomerservice.knowledge.dto;

public record KnowledgeSearchHit(
        Long documentId,
        Long fileId,
        String knowledgeType,
        Long userId,
        String category,
        String fileName,
        String fileType,
        String content,
        Double score,
        Integer pageNumber
) {
}
