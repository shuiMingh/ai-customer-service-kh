package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.OrderSummaryDTO;

import java.util.List;

public interface OrderService {

    List<OrderSummaryDTO> queryOrders(Long userId, String orderNo);

    OrderSummaryDTO createOrder(Long userId, Long productId, String productKeyword, Integer quantity);

    OrderSummaryDTO payOrder(Long userId, String orderNo);

    OrderSummaryDTO cancelOrder(Long userId, String orderNo);

    OrderSummaryDTO requestRefund(Long userId, String orderNo, String reason);
}
