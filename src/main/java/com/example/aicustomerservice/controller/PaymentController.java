package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.dto.PaymentToolRequest;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import com.example.aicustomerservice.service.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final OrderService orderService;

    public PaymentController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PatchMapping("/pay")
    public ApiResponse<OrderSummaryDTO> payOrder(
            @RequestBody PaymentToolRequest request,
            Authentication authentication
    ) {
        return ApiResponse.success(orderService.payOrder(extractUserId(authentication), request.orderNo()));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtAuthenticationFilter.AuthenticatedUser user)) {
            throw new IllegalArgumentException("请先登录后再支付");
        }
        return user.userId();
    }
}
