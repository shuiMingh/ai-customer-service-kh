package com.example.aicustomerservice.document.model;

public record PageProcessResult(
        int pageNumber,
        String text,
        Double ocrConfidence,
        String processType,
        boolean success,
        String errorMessage
) {
}
