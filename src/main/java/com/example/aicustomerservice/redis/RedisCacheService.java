package com.example.aicustomerservice.redis;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class RedisCacheService {

    private static final Duration RAG_ANSWER_TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate stringRedisTemplate;

    public RedisCacheService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public Optional<String> getRagAnswer(Long userId, String question) {
        if (question == null || question.isBlank()) {
            return Optional.empty();
        }
        try {
            String value = stringRedisTemplate.opsForValue().get(ragAnswerKey(userId, question));
            return Optional.ofNullable(value).filter(answer -> !answer.isBlank());
        } catch (DataAccessException ignored) {
            return Optional.empty();
        }
    }

    public void cacheRagAnswer(Long userId, String question, String answer) {
        if (question == null || question.isBlank() || answer == null || answer.isBlank()) {
            return;
        }
        try {
            stringRedisTemplate.opsForValue().set(ragAnswerKey(userId, question), answer, RAG_ANSWER_TTL);
        } catch (DataAccessException ignored) {
            // RAG cache is best-effort; retrieval and MySQL records still work.
        }
    }

    public String ragAnswerKey(Long userId, String question) {
        String scope = userId == null ? "public" : "user:" + userId;
        return "rag:cache:" + sha256(scope + ":" + question.trim());
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to hash cache key", exception);
        }
    }
}
