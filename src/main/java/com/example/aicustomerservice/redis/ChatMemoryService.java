package com.example.aicustomerservice.redis;

import com.example.aicustomerservice.dto.ChatMessage;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatMemoryService {

    private static final int MAX_RECENT_MESSAGES = 20;

    private final RedisTemplate<String, ChatMessage> chatMemoryRedisTemplate;

    public ChatMemoryService(RedisTemplate<String, ChatMessage> chatMemoryRedisTemplate) {
        this.chatMemoryRedisTemplate = chatMemoryRedisTemplate;
    }

    public void saveMessage(Long userId, String sessionId, ChatMessage message) {
        if (userId == null || sessionId == null || sessionId.isBlank() || !isValidMessage(message)) {
            return;
        }
        String key = memoryKey(userId, sessionId);
        try {
            chatMemoryRedisTemplate.opsForList().rightPush(key, sanitize(message));
            chatMemoryRedisTemplate.opsForList().trim(key, -MAX_RECENT_MESSAGES, -1);
        } catch (DataAccessException ignored) {
            // Redis memory is an optimization; MySQL remains the durable chat store.
        }
    }

    public List<ChatMessage> getRecentMessages(Long userId, String sessionId) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return List.of();
        }
        try {
            List<ChatMessage> messages = chatMemoryRedisTemplate.opsForList()
                    .range(memoryKey(userId, sessionId), 0, -1);
            return messages == null ? List.of() : messages;
        } catch (DataAccessException ignored) {
            return List.of();
        }
    }

    public void clearMemory(Long userId, String sessionId) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        try {
            chatMemoryRedisTemplate.delete(memoryKey(userId, sessionId));
        } catch (DataAccessException ignored) {
            // No-op when Redis is temporarily unavailable.
        }
    }

    private String memoryKey(Long userId, String sessionId) {
        return "chat:memory:" + userId + ":" + sessionId;
    }

    private boolean isValidMessage(ChatMessage message) {
        return message != null
                && message.role() != null
                && !message.role().isBlank()
                && message.content() != null
                && !message.content().isBlank();
    }

    private ChatMessage sanitize(ChatMessage message) {
        return new ChatMessage(message.role().trim().toLowerCase(), message.content().trim());
    }
}
