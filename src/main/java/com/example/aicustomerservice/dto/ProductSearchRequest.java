package com.example.aicustomerservice.dto;

import java.math.BigDecimal;

public record ProductSearchRequest(
        String keyword,
        String category,
        BigDecimal maxPrice,
        String scene
) {
}
