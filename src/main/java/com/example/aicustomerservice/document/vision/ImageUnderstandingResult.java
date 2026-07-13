package com.example.aicustomerservice.document.vision;

public record ImageUnderstandingResult(
        boolean supported,
        String text,
        String message
) {
}
