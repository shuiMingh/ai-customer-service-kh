package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.CheckoutToolRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CheckoutIntentRouter {

    private static final Pattern QUANTITY_PATTERN = Pattern.compile("(\\d+)\\s*(个|件|台|把)?");

    public Optional<CheckoutToolRequest> route(List<ChatMessage> messages) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage == null || latestUserMessage.isBlank()) {
            return Optional.empty();
        }
        if (!containsAny(latestUserMessage, "下单", "购买", "买一个", "帮我买", "拍下")) {
            return Optional.empty();
        }
        return Optional.of(new CheckoutToolRequest(
                null,
                extractProductKeyword(latestUserMessage),
                extractQuantity(latestUserMessage)
        ));
    }

    private String extractProductKeyword(String message) {
        String[] candidates = {"机械键盘", "键盘", "深海手机 X1", "手机", "显示器", "鼠标"};
        for (String candidate : candidates) {
            if (message.contains(candidate)) {
                return candidate;
            }
        }
        return message.replace("帮我", "").replace("下单", "").replace("购买", "").replace("买", "").trim();
    }

    private Integer extractQuantity(String message) {
        Matcher matcher = QUANTITY_PATTERN.matcher(message);
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return 1;
            }
        }
        return 1;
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
