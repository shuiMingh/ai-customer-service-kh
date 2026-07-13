package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.CheckoutToolRequest;
import com.example.aicustomerservice.dto.CheckoutToolResult;
import com.example.aicustomerservice.dto.OrderSummaryDTO;
import org.springframework.stereotype.Service;

@Service
public class CheckoutTool {

    private final OrderService orderService;

    public CheckoutTool(OrderService orderService) {
        this.orderService = orderService;
    }

    public CheckoutToolResult execute(CheckoutToolRequest request, Long userId) {
        try {
            OrderSummaryDTO order = orderService.createOrder(
                    userId,
                    request == null ? null : request.productId(),
                    request == null ? null : request.productKeyword(),
                    request == null ? null : request.quantity()
            );
            return new CheckoutToolResult("checkoutTool", "createOrder", true, order, "下单成功");
        } catch (IllegalArgumentException exception) {
            return new CheckoutToolResult("checkoutTool", "createOrder", false, null, exception.getMessage());
        }
    }
}
