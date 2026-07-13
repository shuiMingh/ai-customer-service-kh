package com.example.aicustomerservice.knowledge.service;

import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchHit;
import com.example.aicustomerservice.knowledge.dto.KnowledgeUploadResponse;
import org.springframework.ai.document.Document;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface KnowledgeService {

    KnowledgeUploadResponse upload(MultipartFile file);

    KnowledgeUploadResponse upload(MultipartFile file, String category);

    KnowledgeUploadResponse uploadPrivate(MultipartFile file, Long userId);

    List<KnowledgeSearchHit> search(String query);

    List<KnowledgeSearchHit> search(String query, String category, Integer topK);

    List<KnowledgeSearchHit> search(String query, String category, Integer topK, Long userId);

    int ingestDocuments(List<Document> documents);

    int deleteByFileId(Long fileId, Long userId);
}
