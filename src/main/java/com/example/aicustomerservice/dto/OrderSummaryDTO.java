package com.example.aicustomerservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderSummaryDTO(
        Long id,
        String orderNo,
        Long productId,
        String productName,
        Integer quantity,
        BigDecimal payAmount,
        String orderStatus,
        String deliveryStatus,
        String logisticsNo,
        LocalDateTime estimatedDeliveryTime,
        String refundStatus
) {
}
