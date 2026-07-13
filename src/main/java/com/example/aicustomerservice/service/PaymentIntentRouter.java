package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.PaymentToolRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PaymentIntentRouter {

    private static final Pattern ORDER_NO_PATTERN = Pattern.compile("ORD\\d+[A-Z0-9]*");

    public Optional<PaymentToolRequest> route(List<ChatMessage> messages) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage == null || latestUserMessage.isBlank()) {
            return Optional.empty();
        }
        if (!containsAny(latestUserMessage, "支付", "付款", "去结算", "把订单支付了")) {
            return Optional.empty();
        }
        return Optional.of(new PaymentToolRequest(extractOrderNo(latestUserMessage)));
    }

    private String extractOrderNo(String message) {
        Matcher matcher = ORDER_NO_PATTERN.matcher(message);
        return matcher.find() ? matcher.group() : null;
    }

    private boolean containsAny(String message, String... keywords) {
        for (String keyword : keywords) {
            if (message.contains(keyword)) {
                return true;
            }
        }
        return false;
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
