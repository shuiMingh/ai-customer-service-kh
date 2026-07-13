package com.example.aicustomerservice.document.ocr;

public record OcrResult(
        String text,
        Double confidence,
        String language,
        boolean success,
        String errorMessage
) {
}
