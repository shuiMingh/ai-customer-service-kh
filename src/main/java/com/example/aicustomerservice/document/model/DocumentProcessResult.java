package com.example.aicustomerservice.document.model;

import java.util.List;

public record DocumentProcessResult(
        Long fileId,
        String fileName,
        DocumentType documentType,
        DocumentProcessStatus status,
        int pageCount,
        int successPages,
        int failedPages,
        int chunkCount,
        String errorMessage,
        List<PageProcessResult> pages
) {
}
