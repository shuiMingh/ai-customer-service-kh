package com.example.aicustomerservice.document.model;

public enum DocumentProcessStatus {
    UPLOADED,
    DETECTING,
    PARSING,
    OCR_PROCESSING,
    TEXT_CLEANING,
    CHUNKING,
    EMBEDDING,
    COMPLETED,
    NEED_VISION_PROCESSING,
    FAILED
}
