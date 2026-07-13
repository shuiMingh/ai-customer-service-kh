package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.dto.PaymentToolRequest;
import com.example.aicustomerservice.dto.PaymentToolResult;
import org.springframework.stereotype.Service;

@Service
public class PaymentTool {

    private final OrderService orderService;

    public PaymentTool(OrderService orderService) {
        this.orderService = orderService;
    }

    public PaymentToolResult execute(PaymentToolRequest request, Long userId) {
        try {
            OrderSummaryDTO order = orderService.payOrder(
                    userId,
                    request == null ? null : request.orderNo()
            );
            return new PaymentToolResult("paymentTool", "payOrder", true, order, "支付成功");
        } catch (IllegalArgumentException exception) {
            return new PaymentToolResult("paymentTool", "payOrder", false, null, exception.getMessage());
        }
    }
}
