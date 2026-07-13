package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ChatRequest;
import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.ChatResponse;
import com.example.aicustomerservice.dto.ModelOption;
import com.example.aicustomerservice.dto.SessionResponse;
import com.example.aicustomerservice.redis.ChatMemoryService;
import com.example.aicustomerservice.service.AgentOrchestratorService;
import com.example.aicustomerservice.service.ChatSession;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import com.example.aicustomerservice.service.ModelService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@RestController
@RequestMapping("/api")
public class ChatController {

    private static final MediaType UTF8_TEXT_PLAIN =
            new MediaType("text", "plain", StandardCharsets.UTF_8);

    private final AgentOrchestratorService agentOrchestratorService;
    private final ChatSession chatSession;
    private final ChatMemoryService chatMemoryService;
    private final ModelService modelService;

    public ChatController(
            AgentOrchestratorService agentOrchestratorService,
            ChatSession chatSession,
            ChatMemoryService chatMemoryService,
            ModelService modelService
    ) {
        this.agentOrchestratorService = agentOrchestratorService;
        this.chatSession = chatSession;
        this.chatMemoryService = chatMemoryService;
        this.modelService = modelService;
    }

    @GetMapping("/models")
    public List<ModelOption> listModels() {
        return modelService.listModels();
    }

    @PostMapping("/sessions")
    public SessionResponse createSession(
            @RequestBody(required = false) ChatRequest request,
            Authentication authentication
    ) {
        String resolvedModel = modelService.resolveModel(request == null ? null : request.model());
        ChatSession.SessionState sessionState = chatSession.createEmpty(resolvedModel, extractUserId(authentication));
        return toSessionResponse(sessionState);
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<SessionResponse> getSession(@PathVariable String sessionId) {
        ChatSession.SessionState sessionState = chatSession.get(sessionId);
        if (sessionState == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toSessionResponse(sessionState));
    }

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request, Authentication authentication) {
        ChatSession.SessionState sessionState = prepareSession(request, authentication);
        Long userId = extractUserId(authentication);
        List<ChatMessage> agentMessages = buildAgentMessages(sessionState, userId);
        AgentOrchestratorService.AgentChatResult agentResult = agentOrchestratorService.chatWithSources(
                sessionState.getModel(),
                agentMessages,
                userId
        );
        String answer = agentResult.answer();
        saveShortMemory(userId, sessionState.getSessionId(), latestUserMessage(sessionState.getMessages()), answer);
        ChatSession.SessionState updatedSession = chatSession.appendAssistantMessage(sessionState.getSessionId(), answer);

        return new ChatResponse(
                updatedSession.getSessionId(),
                updatedSession.getModel(),
                answer,
                updatedSession.getMessages(),
                agentResult.sources()
        );
    }

    @PostMapping(value = "/chat/stream", produces = "text/event-stream;charset=UTF-8")
    public ResponseEntity<SseEmitter> streamChat(@RequestBody ChatRequest request, Authentication authentication) {
        ChatSession.SessionState sessionState = prepareSession(request, authentication);
        Long userId = extractUserId(authentication);
        List<ChatMessage> agentMessages = buildAgentMessages(sessionState, userId);
        SseEmitter emitter = new SseEmitter(0L);
        AtomicReference<StringBuilder> answerRef = new AtomicReference<>(new StringBuilder());

        AgentOrchestratorService.AgentStreamResult agentResult = agentOrchestratorService.streamChatWithSources(
                        sessionState.getModel(),
                        agentMessages,
                        userId
                );
        agentResult.stream()
                .subscribe(
                        chunk -> {
                            answerRef.get().append(chunk);
                            try {
                                emitter.send(chunk, UTF8_TEXT_PLAIN);
                            } catch (Exception e) {
                                emitter.completeWithError(e);
                            }
                        },
                        emitter::completeWithError,
                        () -> {
                            String answer = agentOrchestratorService.ensureSourceCitations(
                                    answerRef.get().toString(),
                                    agentResult.sources()
                            );
                            if (!answer.equals(answerRef.get().toString())) {
                                String suffix = answer.substring(answerRef.get().length());
                                answerRef.get().append(suffix);
                                try {
                                    emitter.send(suffix, UTF8_TEXT_PLAIN);
                                } catch (Exception e) {
                                    emitter.completeWithError(e);
                                    return;
                                }
                            }
                            saveShortMemory(
                                    userId,
                                    sessionState.getSessionId(),
                                    latestUserMessage(sessionState.getMessages()),
                                    answer
                            );
                            chatSession.appendAssistantMessage(
                                    sessionState.getSessionId(),
                                    answer
                            );
                            try {
                                emitter.send(
                                        SseEmitter.event()
                                                .name("sources")
                                                .data(agentResult.sources())
                                );
                            } catch (Exception e) {
                                emitter.completeWithError(e);
                                return;
                            }
                            emitter.complete();
                        }
                );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "event-stream", StandardCharsets.UTF_8));
        headers.add("X-Session-Id", sessionState.getSessionId());
        headers.add("X-Model", sessionState.getModel());

        return ResponseEntity.ok()
                .headers(headers)
                .body(emitter);
    }

    private ChatSession.SessionState prepareSession(ChatRequest request, Authentication authentication) {
        if (request == null) {
            throw new IllegalArgumentException("Request body must not be null");
        }

        String resolvedModel = modelService.resolveModel(request.model());
        return chatSession.getOrCreate(
                request.sessionId(),
                resolvedModel,
                request.messages(),
                extractUserId(authentication)
        );
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtAuthenticationFilter.AuthenticatedUser authenticatedUser) {
            return authenticatedUser.userId();
        }
        return null;
    }

    private List<ChatMessage> buildAgentMessages(ChatSession.SessionState sessionState, Long userId) {
        if (userId == null) {
            return sessionState.getMessages();
        }
        List<ChatMessage> recentMessages = chatMemoryService.getRecentMessages(userId, sessionState.getSessionId());
        ChatMessage latestUserMessage = latestUserMessage(sessionState.getMessages());
        if (recentMessages.isEmpty()) {
            return sessionState.getMessages();
        }
        if (latestUserMessage == null || containsMessage(recentMessages, latestUserMessage)) {
            return recentMessages;
        }
        java.util.ArrayList<ChatMessage> mergedMessages = new java.util.ArrayList<>(recentMessages);
        mergedMessages.add(latestUserMessage);
        return mergedMessages;
    }

    private void saveShortMemory(Long userId, String sessionId, ChatMessage userMessage, String answer) {
        if (userId == null) {
            return;
        }
        if (userMessage != null) {
            chatMemoryService.saveMessage(userId, sessionId, userMessage);
        }
        if (answer != null && !answer.isBlank()) {
            chatMemoryService.saveMessage(userId, sessionId, new ChatMessage("assistant", answer));
        }
    }

    private ChatMessage latestUserMessage(List<ChatMessage> messages) {
        if (messages == null) {
            return null;
        }
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage message = messages.get(i);
            if (message != null && "user".equalsIgnoreCase(message.role())) {
                return message;
            }
        }
        return null;
    }

    private boolean containsMessage(List<ChatMessage> messages, ChatMessage target) {
        return messages.stream().anyMatch(message ->
                message != null
                        && target.role().equalsIgnoreCase(message.role())
                        && target.content().equals(message.content())
        );
    }

    private SessionResponse toSessionResponse(ChatSession.SessionState sessionState) {
        return new SessionResponse(
                sessionState.getSessionId(),
                sessionState.getModel(),
                sessionState.getMessages()
        );
    }
}
