package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.StockToolRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class StockIntentRouter {

    public Optional<StockToolRequest> route(List<ChatMessage> messages) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage == null || latestUserMessage.isBlank()) {
            return Optional.empty();
        }
        if (!containsAny(latestUserMessage, "库存", "还有货吗", "还有多少", "有货吗", "剩多少")) {
            return Optional.empty();
        }
        return Optional.of(new StockToolRequest(null, extractProductKeyword(latestUserMessage)));
    }

    private String extractProductKeyword(String message) {
        String[] candidates = {"机械键盘", "键盘", "深海手机 X1", "手机", "显示器", "鼠标"};
        for (String candidate : candidates) {
            if (message.contains(candidate)) {
                return candidate;
            }
        }
        return message.trim();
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
