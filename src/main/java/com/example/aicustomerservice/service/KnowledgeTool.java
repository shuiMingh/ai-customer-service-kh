package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.KnowledgeToolRequest;
import com.example.aicustomerservice.dto.KnowledgeToolResult;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchHit;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class KnowledgeTool {

    private final KnowledgeService knowledgeService;

    public KnowledgeTool(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    public KnowledgeToolResult execute(KnowledgeToolRequest request) {
        return execute(request, request == null ? null : request.userId());
    }

    public KnowledgeToolResult execute(KnowledgeToolRequest request, Long userId) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            return new KnowledgeToolResult("knowledgeTool", "unknown", false, null, "missing knowledge action");
        }

        if (!"searchKnowledge".equals(request.action().trim())) {
            return new KnowledgeToolResult("knowledgeTool", request.action(), false, null, "unsupported knowledge action");
        }

        String query = buildQuery(request);
        Long effectiveUserId = userId == null ? request.userId() : userId;
        List<KnowledgeSearchHit> documents = knowledgeService.search(query, request.category(), null, effectiveUserId);
        return new KnowledgeToolResult(
                "knowledgeTool",
                "searchKnowledge",
                true,
                documents,
                "found " + documents.size() + " knowledge chunks"
        );
    }

    public String toolSchemaDescription() {
        return """
                Tool name: knowledgeTool
                Available actions:
                1. searchKnowledge
                   description: Search manuals, after-sales rules, FAQ, or promotion policies.
                   input schema: {"action":"searchKnowledge","keyword":"手机 防水","category":"商品说明书","productName":"深海手机 X1"}
                """;
    }

    private String buildQuery(KnowledgeToolRequest request) {
        StringBuilder query = new StringBuilder();
        append(query, request.productName());
        append(query, request.category());
        append(query, request.keyword());
        return query.toString().trim();
    }

    private void append(StringBuilder builder, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (!builder.isEmpty()) {
            builder.append(' ');
        }
        builder.append(value.trim());
    }
}
