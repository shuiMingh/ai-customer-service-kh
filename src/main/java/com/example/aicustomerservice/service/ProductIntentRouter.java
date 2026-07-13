package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.ProductToolRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ProductIntentRouter {

    private static final Pattern PRODUCT_ID_PATTERN = Pattern.compile(
            "(?:id|ID|Id)\\s*[:：]?\\s*(\\d+)|商品\\s*(\\d+)|编号\\s*(\\d+)"
    );
    private static final Pattern MAX_PRICE_PATTERN = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(?:元|块)(?:钱)?\\s*(?:以内|以下|之内)?"
    );

    public Optional<ProductToolRequest> route(List<ChatMessage> messages) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage == null || latestUserMessage.isBlank()) {
            return Optional.empty();
        }

        String normalized = latestUserMessage.toLowerCase(Locale.ROOT).trim();

        if (isListIntent(normalized)) {
            return Optional.of(new ProductToolRequest("listProducts", null, null, null, null, null));
        }

        Long productId = extractProductId(latestUserMessage);
        if (productId != null && isDetailIntent(normalized)) {
            return Optional.of(new ProductToolRequest("getProductDetail", productId, null, null, null, null));
        }

        if (isSearchIntent(normalized)) {
            return Optional.of(new ProductToolRequest(
                    "searchProducts",
                    null,
                    extractSearchKeyword(latestUserMessage),
                    extractSearchCategory(latestUserMessage),
                    extractMaxPrice(latestUserMessage),
                    extractScene(latestUserMessage)
            ));
        }

        return Optional.empty();
    }

    private boolean isListIntent(String message) {
        return containsAny(message,
                "商品列表",
                "有哪些商品",
                "有什么商品",
                "推荐几个",
                "推荐一些",
                "看看商品",
                "商品都有哪些",
                "列出商品",
                "所有商品",
                "有什么好卖的"
        );
    }

    private boolean isDetailIntent(String message) {
        return containsAny(message,
                "详情",
                "详细",
                "介绍一下",
                "看一下",
                "这个商品",
                "商品详情",
                "这个产品"
        );
    }

    private boolean isSearchIntent(String message) {
        return containsAny(message,
                "找",
                "搜索",
                "查询",
                "有没有",
                "帮我找",
                "筛选",
                "查找",
                "看看有没有",
                "适合"
        );
    }

    private boolean containsAny(String message, String... keywords) {
        for (String keyword : keywords) {
            if (message.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private Long extractProductId(String message) {
        Matcher matcher = PRODUCT_ID_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }

        String idText = firstNonBlank(matcher.group(1), matcher.group(2), matcher.group(3));
        if (idText == null) {
            return null;
        }

        try {
            return Long.parseLong(idText);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String extractSearchKeyword(String message) {
        String matchedKeyword = extractKnownKeyword(message);
        if (matchedKeyword != null) {
            return matchedKeyword;
        }

        String keyword = message
                .replaceAll("帮我", "")
                .replaceAll("请帮我", "")
                .replaceAll("推荐一个", "")
                .replaceAll("推荐一款", "")
                .replaceAll("推荐", "")
                .replaceAll("找一下", "")
                .replaceAll("找找", "")
                .replaceAll("看看有没有", "")
                .replaceAll("有没有", "")
                .replaceAll("我想", "")
                .replaceAll("查询", "")
                .replaceAll("搜索", "")
                .replaceAll("查找", "")
                .replaceAll("找", "")
                .replaceAll("商品", "")
                .replaceAll("产品", "")
                .replaceAll("一下", "")
                .replaceAll("\\d+(?:\\.\\d+)?\\s*(?:元|块)(?:钱)?\\s*(?:以内|以下|之内)?", "")
                .replaceAll("适合打?游戏的?", "")
                .replaceAll("打?游戏", "")
                .replaceAll("办公", "")
                .replaceAll("电竞", "")
                .replaceAll("以内", "")
                .replaceAll("以下", "")
                .replaceAll("之内", "")
                .replaceAll("[，。,.！!？?、\\s]+", " ")
                .trim();

        return keyword.isBlank() ? null : keyword;
    }

    private String extractSearchCategory(String message) {
        if (containsAny(message, "键盘", "鼠标", "显示器", "耳机", "外设")) {
            return "电脑外设";
        }
        if (containsAny(message, "电脑", "笔记本")) {
            return "电脑外设";
        }
        return null;
    }

    private BigDecimal extractMaxPrice(String message) {
        Matcher matcher = MAX_PRICE_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }

        try {
            return new BigDecimal(matcher.group(1));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String extractScene(String message) {
        if (containsAny(message, "游戏", "打游戏", "电竞")) {
            return "游戏";
        }
        if (containsAny(message, "办公", "学习", "上班")) {
            return "办公";
        }
        return null;
    }

    private String extractKnownKeyword(String message) {
        String[] keywords = {"机械键盘", "键盘", "鼠标", "显示器", "耳机", "笔记本", "电脑"};
        for (String keyword : keywords) {
            if (message.contains(keyword)) {
                return keyword;
            }
        }
        return null;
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

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
