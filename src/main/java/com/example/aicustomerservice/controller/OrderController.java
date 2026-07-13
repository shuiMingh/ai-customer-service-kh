package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.dto.OrderActionRequest;
import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import com.example.aicustomerservice.service.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/query")
    public ApiResponse<List<OrderSummaryDTO>> queryOrder(
            @RequestParam(required = false) String orderNo,
            Authentication authentication
    ) {
        return ApiResponse.success(orderService.queryOrders(extractUserId(authentication), orderNo));
    }

    @PatchMapping("/cancel")
    public ApiResponse<OrderSummaryDTO> cancelOrder(
            @RequestBody OrderActionRequest request,
            Authentication authentication
    ) {
        return ApiResponse.success(orderService.cancelOrder(extractUserId(authentication), request.orderNo()));
    }

    @PatchMapping("/refund")
    public ApiResponse<OrderSummaryDTO> refundOrder(
            @RequestBody OrderActionRequest request,
            Authentication authentication
    ) {
        return ApiResponse.success(orderService.requestRefund(
                extractUserId(authentication),
                request.orderNo(),
                request.reason()
        ));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtAuthenticationFilter.AuthenticatedUser user)) {
            throw new IllegalArgumentException("请先登录后再操作订单");
        }
        return user.userId();
    }
}
