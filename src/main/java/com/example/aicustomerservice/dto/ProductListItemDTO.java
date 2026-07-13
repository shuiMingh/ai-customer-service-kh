package com.example.aicustomerservice.dto;

import java.math.BigDecimal;

public record ProductListItemDTO(
        Long id,
        String name,
        BigDecimal price,
        Integer stock
) {
}
