package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.dto.OrderToolRequest;
import com.example.aicustomerservice.dto.OrderToolResult;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OrderTool {

    private final OrderService orderService;

    public OrderTool(OrderService orderService) {
        this.orderService = orderService;
    }

    public OrderToolResult execute(OrderToolRequest request, Long userId) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            return new OrderToolResult("orderTool", "unknown", false, null, "缺少有效的订单操作");
        }

        try {
            return switch (request.action().trim()) {
                case "queryOrder" -> queryOrder(userId, request.orderNo());
                case "cancelOrder" -> cancelOrder(userId, request.orderNo());
                case "requestRefund" -> requestRefund(userId, request.orderNo(), request.reason());
                default -> new OrderToolResult("orderTool", request.action(), false, null, "不支持的订单操作");
            };
        } catch (IllegalArgumentException exception) {
            return new OrderToolResult("orderTool", request.action(), false, null, exception.getMessage());
        }
    }

    public String toolSchemaDescription() {
        return """
                Tool name: orderTool
                Available actions:
                1. queryOrder
                   description: Query the current user's orders or a specific order by order number.
                   input schema: {"action":"queryOrder","orderNo":"ORD202607080001","reason":null}
                2. cancelOrder
                   description: Cancel one order when the order is not shipped yet.
                   input schema: {"action":"cancelOrder","orderNo":"ORD202607080001","reason":null}
                3. requestRefund
                   description: Request refund for an order.
                   input schema: {"action":"requestRefund","orderNo":"ORD202607080002","reason":"不想要了"}
                """;
    }

    private OrderToolResult queryOrder(Long userId, String orderNo) {
        List<OrderSummaryDTO> orders = orderService.queryOrders(userId, orderNo);
        return new OrderToolResult("orderTool", "queryOrder", true, orders, "找到 " + orders.size() + " 条订单");
    }

    private OrderToolResult cancelOrder(Long userId, String orderNo) {
        OrderSummaryDTO order = orderService.cancelOrder(userId, orderNo);
        return new OrderToolResult("orderTool", "cancelOrder", true, order, "订单已取消");
    }

    private OrderToolResult requestRefund(Long userId, String orderNo, String reason) {
        OrderSummaryDTO order = orderService.requestRefund(userId, orderNo, reason);
        return new OrderToolResult("orderTool", "requestRefund", true, order, "退款申请已提交");
    }
}
