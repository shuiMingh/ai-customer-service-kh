package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.dto.CheckoutToolRequest;
import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import com.example.aicustomerservice.service.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkout")
public class CheckoutController {

    private final OrderService orderService;

    public CheckoutController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/create")
    public ApiResponse<OrderSummaryDTO> createOrder(
            @RequestBody CheckoutToolRequest request,
            Authentication authentication
    ) {
        return ApiResponse.success(orderService.createOrder(
                extractUserId(authentication),
                request.productId(),
                request.productKeyword(),
                request.quantity()
        ));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtAuthenticationFilter.AuthenticatedUser user)) {
            throw new IllegalArgumentException("请先登录后再下单");
        }
        return user.userId();
    }
}
