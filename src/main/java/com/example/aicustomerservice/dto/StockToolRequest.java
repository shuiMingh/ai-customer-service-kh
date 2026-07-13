package com.example.aicustomerservice.dto;

public record StockToolRequest(
        Long productId,
        String productKeyword
) {
}
