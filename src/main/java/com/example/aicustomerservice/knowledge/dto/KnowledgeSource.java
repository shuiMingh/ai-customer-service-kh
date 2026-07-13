package com.example.aicustomerservice.knowledge.dto;

public record KnowledgeSource(
        int sourceIndex,
        Long fileId,
        String fileName,
        String category,
        String fileType,
        Integer pageNumber,
        Double score
) {
}
