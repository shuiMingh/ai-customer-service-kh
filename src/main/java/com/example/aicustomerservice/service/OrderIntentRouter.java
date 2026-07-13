package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.OrderToolRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class OrderIntentRouter {

    private static final Pattern ORDER_NO_PATTERN = Pattern.compile("(ORD\\d{6,}|订单号\\s*[:：]?\\s*([A-Za-z0-9_-]+))");

    public Optional<OrderToolRequest> route(List<ChatMessage> messages) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage == null || latestUserMessage.isBlank()) {
            return Optional.empty();
        }

        if (!isOrderIntent(latestUserMessage)) {
            return Optional.empty();
        }

        String orderNo = extractOrderNo(latestUserMessage);
        if (containsAny(latestUserMessage, "取消订单", "取消这单", "撤销订单")) {
            return Optional.of(new OrderToolRequest("cancelOrder", orderNo, null));
        }
        if (containsAny(latestUserMessage, "退款", "申请退款", "退货")) {
            return Optional.of(new OrderToolRequest("requestRefund", orderNo, extractReason(latestUserMessage)));
        }
        return Optional.of(new OrderToolRequest("queryOrder", orderNo, null));
    }

    private boolean isOrderIntent(String message) {
        return containsAny(message, "订单", "物流", "快递", "发货", "到货", "退款", "退货", "取消订单");
    }

    private boolean containsAny(String message, String... keywords) {
        for (String keyword : keywords) {
            if (message.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String extractOrderNo(String message) {
        Matcher matcher = ORDER_NO_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }
        String value = matcher.group(1);
        if (value != null && value.startsWith("订单号")) {
            return matcher.group(2);
        }
        return value;
    }

    private String extractReason(String message) {
        String reason = message
                .replace("申请退款", "")
                .replace("退款", "")
                .replace("退货", "")
                .replace("订单", "")
                .trim();
        return reason.isBlank() ? null : reason;
    }

    private String extractLatestUserMessage(List<ChatMessage> messages) {
        if (messages == null) {
            return null;
        }
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage message = messages.get(i);
            if (message != null && "user".equalsIgnoreCase(message.role())) {
                return message.content();
            }
        }
        return null;
    }
}
