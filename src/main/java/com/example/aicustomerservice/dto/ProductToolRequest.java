package com.example.aicustomerservice.dto;

import java.math.BigDecimal;

public record ProductToolRequest(
        String action,
        Long productId,
        String keyword,
        String category,
        BigDecimal maxPrice,
        String scene
) {
}
