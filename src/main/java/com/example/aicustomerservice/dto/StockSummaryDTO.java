package com.example.aicustomerservice.dto;

import java.math.BigDecimal;

public record StockSummaryDTO(
        Long productId,
        String productName,
        BigDecimal price,
        Integer stock
) {
}
