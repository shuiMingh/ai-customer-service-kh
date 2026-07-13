package com.example.aicustomerservice.dto;

public record ModelOption(
        String id,
        String label,
        String description,
        boolean defaultModel
) {
}
