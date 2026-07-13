package com.example.aicustomerservice.dto;

public record CheckoutToolRequest(
        Long productId,
        String productKeyword,
        Integer quantity
) {
}
