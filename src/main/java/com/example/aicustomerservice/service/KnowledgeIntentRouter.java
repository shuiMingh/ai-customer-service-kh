package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.KnowledgeToolRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class KnowledgeIntentRouter {

    public Optional<KnowledgeToolRequest> route(List<ChatMessage> messages) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage == null || latestUserMessage.isBlank()) {
            return Optional.empty();
        }

        if (!isKnowledgeIntent(latestUserMessage)) {
            return Optional.empty();
        }

        return Optional.of(new KnowledgeToolRequest(
                "searchKnowledge",
                extractKeyword(latestUserMessage),
                extractCategory(latestUserMessage),
                extractProductName(latestUserMessage),
                null
        ));
    }

    private boolean isKnowledgeIntent(String message) {
        return containsAny(message,
                "说明书", "手册", "参数", "防水", "防尘", "售后", "保修",
                "退货", "退款", "换货", "优惠", "活动", "政策", "规则",
                "faq", "FAQ", "常见问题", "支持", "能不能", "可以吗", "无线充电", "NFC"
        );
    }

    private String extractKeyword(String message) {
        String productName = extractProductName(message);
        if (productName != null && message.contains("防水")) {
            return productName + " 防水";
        }
        if (containsAny(message, "售后", "保修", "退货", "退款", "换货")) {
            return "售后";
        }
        if (containsAny(message, "优惠", "折扣", "活动")) {
            return "优惠";
        }
        return message.trim();
    }

    private String extractCategory(String message) {
        if (containsAny(message, "售后", "保修", "退货", "退款", "换货")) {
            return "售后规则";
        }
        if (containsAny(message, "优惠", "活动", "折扣")) {
            return "优惠政策";
        }
        if (containsAny(message, "faq", "FAQ", "常见问题", "NFC")) {
            return "FAQ";
        }
        if (containsAny(message, "说明书", "手册", "参数", "防水", "防尘", "支持", "无线充电")) {
            return "商品说明书";
        }
        return null;
    }

    private String extractProductName(String message) {
        String[] candidates = {"深海手机 X1", "手机", "机械键盘", "键盘", "显示器"};
        for (String candidate : candidates) {
            if (message.contains(candidate)) {
                return candidate;
            }
        }
        return null;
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
