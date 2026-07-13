package com.example.aicustomerservice.document.service;

import com.example.aicustomerservice.document.model.DocumentType;
import com.example.aicustomerservice.document.model.PageProcessResult;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DocumentIngestService {

    private final KnowledgeService knowledgeService;

    public DocumentIngestService(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    public int ingest(
            List<PageProcessResult> pages,
            Long userId,
            Long fileId,
            String fileName,
            String knowledgeType,
            DocumentType documentType
    ) {
        List<Document> documents = pages.stream()
                .filter(PageProcessResult::success)
                .filter(page -> page.text() != null && !page.text().isBlank())
                .map(page -> new Document(page.text(), metadata(page, userId, fileId, fileName, knowledgeType, documentType)))
                .toList();
        return knowledgeService.ingestDocuments(documents);
    }

    public int deletePrivateVectors(Long fileId, Long userId) {
        return knowledgeService.deleteByFileId(fileId, userId);
    }

    private Map<String, Object> metadata(
            PageProcessResult page,
            Long userId,
            Long fileId,
            String fileName,
            String knowledgeType,
            DocumentType documentType
    ) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("type", knowledgeType);
        metadata.put("knowledgeType", knowledgeType);
        metadata.put("userId", String.valueOf(userId));
        metadata.put("fileId", fileId);
        metadata.put("fileName", fileName);
        metadata.put("fileType", documentType.name());
        metadata.put("category", "private");
        metadata.put("pageNumber", page.pageNumber());
        metadata.put("sourceType", page.processType());
        metadata.put("ocrConfidence", page.ocrConfidence());
        metadata.put("documentType", documentType.name());
        metadata.put("lowOcrConfidence", page.ocrConfidence() != null && page.ocrConfidence() < 60.0);
        return metadata;
    }
}
