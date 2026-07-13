package com.example.aicustomerservice.dto;

public record OrderToolRequest(
        String action,
        String orderNo,
        String reason
) {
}
