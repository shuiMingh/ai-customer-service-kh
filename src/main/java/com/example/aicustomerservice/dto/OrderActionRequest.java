package com.example.aicustomerservice.dto;

public record OrderActionRequest(
        String orderNo,
        String reason
) {
}
