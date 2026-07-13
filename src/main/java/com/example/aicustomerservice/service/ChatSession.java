package com.example.aicustomerservice.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.entity.ChatMessageEntity;
import com.example.aicustomerservice.entity.ChatSessionEntity;
import com.example.aicustomerservice.mapper.ChatMessageMapper;
import com.example.aicustomerservice.mapper.ChatSessionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ChatSession {

    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;

    public ChatSession(
            ChatSessionMapper chatSessionMapper,
            ChatMessageMapper chatMessageMapper
    ) {
        this.chatSessionMapper = chatSessionMapper;
        this.chatMessageMapper = chatMessageMapper;
    }

    @Transactional
    public SessionState getOrCreate(String sessionId, String model, List<ChatMessage> messages, Long userId) {
        String resolvedSessionId = (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString()
                : sessionId.trim();

        ChatSessionEntity sessionEntity = findSession(resolvedSessionId);
        if (sessionEntity == null) {
            sessionEntity = createSessionEntity(resolvedSessionId, model, userId);
        } else {
            touchSession(sessionEntity, model, userId);
        }

        List<ChatMessage> existingMessages = loadMessages(resolvedSessionId);
        List<ChatMessage> sanitizedMessages = sanitizeMessages(messages);
        if (sanitizedMessages.isEmpty()) {
            return new SessionState(resolvedSessionId, sessionEntity.getModel(), existingMessages);
        }

        if (isPrefix(existingMessages, sanitizedMessages)) {
            appendMessages(resolvedSessionId, sanitizedMessages.subList(existingMessages.size(), sanitizedMessages.size()), existingMessages.size());
            return new SessionState(resolvedSessionId, model, sanitizedMessages);
        }

        if (isPrefix(sanitizedMessages, existingMessages)) {
            return new SessionState(resolvedSessionId, model, existingMessages);
        }

        resetMessages(resolvedSessionId, sanitizedMessages);
        return new SessionState(resolvedSessionId, model, sanitizedMessages);
    }

    @Transactional
    public SessionState appendAssistantMessage(String sessionId, String answer) {
        ChatSessionEntity sessionEntity = findSession(sessionId);
        if (sessionEntity == null) {
            throw new IllegalArgumentException("Session not found: " + sessionId);
        }

        List<ChatMessage> existingMessages = loadMessages(sessionId);
        List<ChatMessage> appendedMessages = new ArrayList<>(existingMessages);
        if (answer != null && !answer.isBlank()) {
            ChatMessage assistantMessage = new ChatMessage("assistant", answer.trim());
            appendMessages(sessionId, List.of(assistantMessage), existingMessages.size());
            appendedMessages.add(assistantMessage);
        }

        touchSession(sessionEntity, sessionEntity.getModel(), sessionEntity.getUserId());
        return new SessionState(sessionId, sessionEntity.getModel(), appendedMessages);
    }

    @Transactional
    public SessionState createEmpty(String model, Long userId) {
        String sessionId = UUID.randomUUID().toString();
        ChatSessionEntity entity = createSessionEntity(sessionId, model, userId);
        return new SessionState(entity.getSessionId(), entity.getModel(), List.of());
    }

    public SessionState get(String sessionId) {
        ChatSessionEntity sessionEntity = findSession(sessionId);
        if (sessionEntity == null) {
            return null;
        }

        return new SessionState(
                sessionEntity.getSessionId(),
                sessionEntity.getModel(),
                loadMessages(sessionId)
        );
    }

    private ChatSessionEntity findSession(String sessionId) {
        return chatSessionMapper.selectOne(
                new LambdaQueryWrapper<ChatSessionEntity>()
                        .eq(ChatSessionEntity::getSessionId, sessionId)
                        .last("limit 1")
        );
    }

    private ChatSessionEntity createSessionEntity(String sessionId, String model, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        ChatSessionEntity entity = ChatSessionEntity.builder()
                .sessionId(sessionId)
                .model(model)
                .userId(userId)
                .createTime(now)
                .updateTime(now)
                .build();
        chatSessionMapper.insert(entity);
        return entity;
    }

    private void touchSession(ChatSessionEntity sessionEntity, String model, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        sessionEntity.setModel(model);
        sessionEntity.setUserId(userId);
        sessionEntity.setUpdateTime(now);
        chatSessionMapper.update(
                null,
                new LambdaUpdateWrapper<ChatSessionEntity>()
                        .eq(ChatSessionEntity::getSessionId, sessionEntity.getSessionId())
                        .set(ChatSessionEntity::getModel, model)
                        .set(ChatSessionEntity::getUserId, userId)
                        .set(ChatSessionEntity::getUpdateTime, now)
        );
    }

    private List<ChatMessage> loadMessages(String sessionId) {
        return chatMessageMapper.selectList(
                        new LambdaQueryWrapper<ChatMessageEntity>()
                                .eq(ChatMessageEntity::getSessionId, sessionId)
                                .orderByAsc(ChatMessageEntity::getMessageOrder)
                                .orderByAsc(ChatMessageEntity::getId)
                ).stream()
                .map(message -> new ChatMessage(message.getRole(), message.getContent()))
                .toList();
    }

    private void resetMessages(String sessionId, List<ChatMessage> messages) {
        chatMessageMapper.delete(
                new LambdaQueryWrapper<ChatMessageEntity>()
                        .eq(ChatMessageEntity::getSessionId, sessionId)
        );

        appendMessages(sessionId, messages, 0);
    }

    private void appendMessages(String sessionId, List<ChatMessage> messages, int startOrder) {
        if (messages == null || messages.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        for (int index = 0; index < messages.size(); index++) {
            ChatMessage message = messages.get(index);
            chatMessageMapper.insert(
                    ChatMessageEntity.builder()
                            .sessionId(sessionId)
                            .role(message.role())
                            .content(message.content())
                            .messageOrder(startOrder + index)
                            .createTime(now)
                            .build()
            );
        }
    }

    private List<ChatMessage> sanitizeMessages(List<ChatMessage> messages) {
        if (messages == null) {
            return List.of();
        }

        return messages.stream()
                .filter(message -> message != null
                        && message.role() != null
                        && message.content() != null
                        && !message.role().isBlank()
                        && !message.content().isBlank())
                .filter(message -> !"system".equalsIgnoreCase(message.role()))
                .map(message -> new ChatMessage(
                        message.role().trim().toLowerCase(),
                        message.content().trim()
                ))
                .toList();
    }

    private boolean isPrefix(List<ChatMessage> source, List<ChatMessage> target) {
        if (source.size() > target.size()) {
            return false;
        }

        for (int index = 0; index < source.size(); index++) {
            ChatMessage left = source.get(index);
            ChatMessage right = target.get(index);
            if (!Objects.equals(left.role(), right.role()) || !Objects.equals(left.content(), right.content())) {
                return false;
            }
        }
        return true;
    }

    public static class SessionState {
        private final String sessionId;
        private final String model;
        private final List<ChatMessage> messages;

        public SessionState(String sessionId, String model, List<ChatMessage> messages) {
            this.sessionId = sessionId;
            this.model = model;
            this.messages = List.copyOf(messages);
        }

        public String getSessionId() {
            return sessionId;
        }

        public String getModel() {
            return model;
        }

        public List<ChatMessage> getMessages() {
            return messages;
        }
    }
}
