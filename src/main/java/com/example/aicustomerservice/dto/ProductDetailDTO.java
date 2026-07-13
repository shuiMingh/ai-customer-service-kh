package com.example.aicustomerservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductDetailDTO(
        Long id,
        String name,
        String category,
        BigDecimal price,
        Integer stock,
        String description,
        LocalDateTime createTime
) {
}
