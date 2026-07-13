package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ChatMessage;
import com.example.aicustomerservice.dto.CheckoutToolRequest;
import com.example.aicustomerservice.dto.CheckoutToolResult;
import com.example.aicustomerservice.dto.KnowledgeToolRequest;
import com.example.aicustomerservice.dto.KnowledgeToolResult;
import com.example.aicustomerservice.dto.OrderSummaryDTO;
import com.example.aicustomerservice.dto.OrderToolRequest;
import com.example.aicustomerservice.dto.OrderToolResult;
import com.example.aicustomerservice.dto.PaymentToolRequest;
import com.example.aicustomerservice.dto.PaymentToolResult;
import com.example.aicustomerservice.dto.ProductToolRequest;
import com.example.aicustomerservice.dto.ProductToolResult;
import com.example.aicustomerservice.dto.StockSummaryDTO;
import com.example.aicustomerservice.dto.StockToolRequest;
import com.example.aicustomerservice.dto.StockToolResult;
import com.example.aicustomerservice.dto.ToolDecision;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchHit;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSource;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.example.aicustomerservice.redis.RedisCacheService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class AgentOrchestratorService {

    private static final int MAX_RAG_CONTEXT_CHARS = 3000;
    private static final int MAX_RAG_HIT_CONTENT_CHARS = 900;

    private final AiChatService aiChatService;
    private final ProductTool productTool;
    private final ProductIntentRouter productIntentRouter;
    private final OrderTool orderTool;
    private final OrderIntentRouter orderIntentRouter;
    private final CheckoutTool checkoutTool;
    private final CheckoutIntentRouter checkoutIntentRouter;
    private final PaymentTool paymentTool;
    private final PaymentIntentRouter paymentIntentRouter;
    private final StockTool stockTool;
    private final StockIntentRouter stockIntentRouter;
    private final KnowledgeTool knowledgeTool;
    private final KnowledgeIntentRouter knowledgeIntentRouter;
    private final KnowledgeService knowledgeService;
    private final RedisCacheService redisCacheService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AgentOrchestratorService(
            AiChatService aiChatService,
            ProductTool productTool,
            ProductIntentRouter productIntentRouter,
            OrderTool orderTool,
            OrderIntentRouter orderIntentRouter,
            CheckoutTool checkoutTool,
            CheckoutIntentRouter checkoutIntentRouter,
            PaymentTool paymentTool,
            PaymentIntentRouter paymentIntentRouter,
            StockTool stockTool,
            StockIntentRouter stockIntentRouter,
            KnowledgeTool knowledgeTool,
            KnowledgeIntentRouter knowledgeIntentRouter,
            KnowledgeService knowledgeService,
            RedisCacheService redisCacheService
    ) {
        this.aiChatService = aiChatService;
        this.productTool = productTool;
        this.productIntentRouter = productIntentRouter;
        this.orderTool = orderTool;
        this.orderIntentRouter = orderIntentRouter;
        this.checkoutTool = checkoutTool;
        this.checkoutIntentRouter = checkoutIntentRouter;
        this.paymentTool = paymentTool;
        this.paymentIntentRouter = paymentIntentRouter;
        this.stockTool = stockTool;
        this.stockIntentRouter = stockIntentRouter;
        this.knowledgeTool = knowledgeTool;
        this.knowledgeIntentRouter = knowledgeIntentRouter;
        this.knowledgeService = knowledgeService;
        this.redisCacheService = redisCacheService;
    }

    public String chat(String model, List<ChatMessage> messages, Long userId) {
        return chatWithSources(model, messages, userId).answer();
    }

    public AgentChatResult chatWithSources(String model, List<ChatMessage> messages, Long userId) {
        ChatPipelineResult result = handle(model, messages, userId, false);
        return new AgentChatResult(result.finalAnswer(), result.sources());
    }

    public Flux<String> streamChat(String model, List<ChatMessage> messages, Long userId) {
        return handle(model, messages, userId, true).stream();
    }

    public AgentStreamResult streamChatWithSources(String model, List<ChatMessage> messages, Long userId) {
        ChatPipelineResult result = handle(model, messages, userId, true);
        return new AgentStreamResult(result.stream(), result.sources());
    }

    private ChatPipelineResult handle(String model, List<ChatMessage> messages, Long userId, boolean stream) {
        Optional<CheckoutToolRequest> checkoutRequest = checkoutIntentRouter.route(messages);
        if (checkoutRequest.isPresent()) {
            CheckoutToolResult toolResult = checkoutTool.execute(checkoutRequest.get(), userId);
            return answerWithContext(model, messages, toolResult, stream);
        }

        Optional<PaymentToolRequest> paymentRequest = paymentIntentRouter.route(messages);
        if (paymentRequest.isPresent()) {
            PaymentToolResult toolResult = paymentTool.execute(paymentRequest.get(), userId);
            return answerWithContext(model, messages, toolResult, stream);
        }

        Optional<OrderToolRequest> orderRequest = orderIntentRouter.route(messages);
        if (orderRequest.isPresent()) {
            OrderToolResult toolResult = orderTool.execute(orderRequest.get(), userId);
            return answerWithContext(model, messages, toolResult, stream);
        }

        Optional<StockToolRequest> stockRequest = stockIntentRouter.route(messages);
        if (stockRequest.isPresent()) {
            StockToolResult toolResult = stockTool.execute(stockRequest.get());
            return answerWithContext(model, messages, toolResult, stream);
        }

        Optional<KnowledgeToolRequest> knowledgeRequest = knowledgeIntentRouter.route(messages);
        if (knowledgeRequest.isPresent()) {
            return answerWithKnowledgeContext(model, messages, knowledgeRequest.get(), userId, stream);
        }

        Optional<ProductToolRequest> routedRequest = productIntentRouter.route(messages);
        if (routedRequest.isPresent()) {
            ProductToolResult toolResult = executeTool(routedRequest.get(), messages);
            return answerWithContext(model, messages, toolResult, stream);
        }

        ToolDecision decision = decideTool(model, messages);
        if (!decision.needTool()) {
            return stream
                    ? new ChatPipelineResult(null, aiChatService.streamChat(model, messages), List.of())
                    : new ChatPipelineResult(aiChatService.chat(model, messages), Flux.empty(), List.of());
        }

        ProductToolResult toolResult = executeTool(decision, messages);
        return answerWithContext(model, messages, toolResult, stream);
    }

    private ChatPipelineResult answerWithContext(String model, List<ChatMessage> messages, Object toolResult, boolean stream) {
        String directAnswer = buildDirectAnswer(toolResult);
        if (directAnswer != null && !directAnswer.isBlank()) {
            return stream
                    ? new ChatPipelineResult(null, Flux.just(directAnswer), List.of())
                    : new ChatPipelineResult(directAnswer, Flux.empty(), List.of());
        }

        if (stream) {
            return new ChatPipelineResult(
                    null,
                    aiChatService.streamChatWithSystemPrompt(
                            model,
                            buildAnswerSystemPrompt(toolResult),
                            messages
                    ),
                    List.of()
            );
        }

        return new ChatPipelineResult(
                aiChatService.chatWithSystemPrompt(
                        model,
                        buildAnswerSystemPrompt(toolResult),
                        messages
                ),
                Flux.empty(),
                List.of()
        );
    }

    private ChatPipelineResult answerWithKnowledgeContext(
            String model,
            List<ChatMessage> messages,
            KnowledgeToolRequest request,
            Long userId,
            boolean stream
    ) {
        String query = buildKnowledgeQuery(messages, request);
        List<KnowledgeSearchHit> hits = knowledgeService.search(query, request.category(), null, userId);
        KnowledgeContext knowledgeContext = buildKnowledgeContext(query, hits);
        if (!stream) {
            Optional<String> cachedAnswer = redisCacheService.getRagAnswer(userId, query);
            if (cachedAnswer.isPresent()) {
                return new ChatPipelineResult(
                        ensureSourceCitations(cachedAnswer.get(), knowledgeContext.sources()),
                        Flux.empty(),
                        knowledgeContext.sources()
                );
            }
        }

        KnowledgeToolResult toolResult = new KnowledgeToolResult(
                "knowledgeTool",
                "searchKnowledge",
                true,
                hits,
                "found " + hits.size() + " knowledge chunks"
        );

        if (hits.isEmpty()) {
            String fallback = "暂时没有检索到相关说明书、售后或 FAQ 内容。您可以换个问法，或者先上传对应知识文件。";
            return stream
                    ? new ChatPipelineResult(null, Flux.just(fallback), List.of())
                    : new ChatPipelineResult(fallback, Flux.empty(), List.of());
        }

        String systemPrompt = buildKnowledgeRagPrompt(query, knowledgeContext);
        if (stream) {
            return new ChatPipelineResult(
                    null,
                    aiChatService.streamChatWithSystemPrompt(model, systemPrompt, messages),
                    knowledgeContext.sources()
            );
        }
        String answer = ensureSourceCitations(
                aiChatService.chatWithSystemPrompt(model, systemPrompt, messages),
                knowledgeContext.sources()
        );
        redisCacheService.cacheRagAnswer(userId, query, answer);
        return new ChatPipelineResult(answer, Flux.empty(), knowledgeContext.sources());
    }

    public String ensureSourceCitations(String answer, List<KnowledgeSource> sources) {
        if (answer == null || answer.isBlank() || sources == null || sources.isEmpty()) {
            return answer;
        }
        if (answer.matches("(?s).*\\[来源\\d+].*")) {
            return answer;
        }
        String sourceIndexes = sources.stream()
                .map(source -> "[来源" + source.sourceIndex() + "]")
                .reduce((left, right) -> left + "、" + right)
                .orElse("");
        return answer.trim() + "\n\n参考来源：" + sourceIndexes;
    }

    private ToolDecision decideTool(String model, List<ChatMessage> messages) {
        String plannerPrompt = """
                You are a tool planner for an ecommerce assistant.
                Decide whether the assistant should call a product tool.
                Output JSON only, with no markdown and no explanation.

                Decision rules:
                1. If the user wants product list, product detail, or product search, set needTool=true.
                2. If the message is about order query/refund/cancel or knowledge/manual/after-sales/promotion, set needTool=false because those are handled by deterministic routers.
                3. If the message is general chat or unrelated to product query, set needTool=false.
                4. toolName can only be "productTool".
                5. action can only be "listProducts", "getProductDetail", or "searchProducts".
                6. If there is no product id, do not choose getProductDetail.
                7. Keep keyword and category in the user's original language. Do not translate them.
                8. If the user mentions a budget, fill maxPrice.
                9. If the user mentions a usage scene, fill scene.

                Product tool schema:
                """ + productTool.toolSchemaDescription() + """

                Output schema example:
                {
                  "needTool": true,
                  "toolName": "productTool",
                  "reason": "The user is asking for products",
                  "toolRequest": {
                    "action": "searchProducts",
                    "productId": null,
                    "keyword": "机械键盘",
                    "category": "电脑外设",
                    "maxPrice": 500,
                    "scene": "游戏"
                  }
                }
                """;

        String plannerResponse = aiChatService.chatWithSystemPrompt(model, plannerPrompt, messages);
        try {
            return objectMapper.readValue(plannerResponse, ToolDecision.class);
        } catch (Exception e) {
            return new ToolDecision(false, null, "Tool decision parse failed", null);
        }
    }

    private String buildDirectAnswer(Object toolResult) {
        if (toolResult instanceof OrderToolResult orderToolResult) {
            return buildOrderAnswer(orderToolResult);
        }
        if (toolResult instanceof CheckoutToolResult checkoutToolResult) {
            return buildCheckoutAnswer(checkoutToolResult);
        }
        if (toolResult instanceof PaymentToolResult paymentToolResult) {
            return buildPaymentAnswer(paymentToolResult);
        }
        if (toolResult instanceof StockToolResult stockToolResult) {
            return buildStockAnswer(stockToolResult);
        }
        if (toolResult instanceof KnowledgeToolResult knowledgeToolResult) {
            return buildKnowledgeAnswer(knowledgeToolResult);
        }
        return null;
    }

    private ProductToolResult executeTool(ToolDecision decision, List<ChatMessage> messages) {
        if (!"productTool".equals(decision.toolName())) {
            return new ProductToolResult(
                    "productTool",
                    "unknown",
                    false,
                    null,
                    "Only productTool is supported for now"
            );
        }
        return executeTool(decision.toolRequest(), messages);
    }

    private ProductToolResult executeTool(ProductToolRequest request, List<ChatMessage> messages) {
        ProductToolResult result = productTool.execute(request);
        if (shouldRetrySearch(result, request, messages)) {
            String fallbackKeyword = extractLatestUserMessage(messages);
            if (fallbackKeyword != null && !fallbackKeyword.isBlank()) {
                return productTool.execute(new ProductToolRequest(
                        "searchProducts",
                        null,
                        fallbackKeyword,
                        null,
                        request.maxPrice(),
                        request.scene()
                ));
            }
        }
        return result;
    }

    private boolean shouldRetrySearch(ProductToolResult result, ProductToolRequest request, List<ChatMessage> messages) {
        if (result == null || request == null) {
            return false;
        }
        if (!"searchProducts".equals(request.action())) {
            return false;
        }
        if (!(result.data() instanceof List<?> dataList)) {
            return false;
        }
        return dataList.isEmpty() && extractLatestUserMessage(messages) != null;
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

    private String buildKnowledgeQuery(List<ChatMessage> messages, KnowledgeToolRequest request) {
        String latestUserMessage = extractLatestUserMessage(messages);
        if (latestUserMessage != null && !latestUserMessage.isBlank()) {
            return latestUserMessage.trim();
        }
        StringBuilder query = new StringBuilder();
        appendQueryPart(query, request.productName());
        appendQueryPart(query, request.category());
        appendQueryPart(query, request.keyword());
        return query.toString().trim();
    }

    private void appendQueryPart(StringBuilder builder, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (!builder.isEmpty()) {
            builder.append(' ');
        }
        builder.append(value.trim());
    }

    private String buildKnowledgeRagPrompt(String query, KnowledgeContext knowledgeContext) {
        String context = knowledgeContext.context();

        return """
                You are a Chinese ecommerce knowledge assistant.
                Answer the user's question only with the retrieved knowledge context below.

                Rules:
                1. Reply in Simplified Chinese.
                2. If the retrieved context clearly answers the question, answer directly and cite the source using the exact format [来源1], [来源2].
                3. If the retrieved context does not contain enough evidence, say the knowledge base does not clearly mention it.
                4. Do not invent product parameters, after-sales rules, or FAQ facts.
                5. If multiple chunks conflict, prefer the chunk with the better score and mention uncertainty.
                6. At the end of the answer, add a "参考来源：" line and list only the source numbers actually used.
                7. Never invent a source number. If the knowledge is insufficient, do not cite a source.

                User query:
                """ + query + """

                Retrieved knowledge:
                """ + context;
    }

    private KnowledgeContext buildKnowledgeContext(String query, List<KnowledgeSearchHit> hits) {
        StringBuilder context = new StringBuilder();
        List<KnowledgeSource> sources = new ArrayList<>();
        Set<String> seenContents = new LinkedHashSet<>();

        for (KnowledgeSearchHit hit : hits) {
            String content = extractRelevantSnippet(query, normalizeKnowledgeContent(hit.content()));
            if (content.isBlank() || !seenContents.add(content)) {
                continue;
            }

            int sourceIndex = sources.size() + 1;
            String renderedHit = renderKnowledgeHit(hit, sourceIndex, truncate(content, MAX_RAG_HIT_CONTENT_CHARS));
            int separatorLength = context.isEmpty() ? 0 : "\n\n---\n\n".length();
            if (context.length() + separatorLength + renderedHit.length() > MAX_RAG_CONTEXT_CHARS) {
                break;
            }
            sources.add(new KnowledgeSource(
                    sourceIndex,
                    hit.fileId(),
                    hit.fileName(),
                    hit.category(),
                    hit.fileType(),
                    hit.pageNumber(),
                    hit.score()
            ));
            if (!context.isEmpty()) {
                context.append("\n\n---\n\n");
            }
            context.append(renderedHit);
        }

        return new KnowledgeContext(context.toString(), List.copyOf(sources));
    }

    private String extractRelevantSnippet(String query, String content) {
        if (content.length() <= MAX_RAG_HIT_CONTENT_CHARS) {
            return content;
        }

        Set<String> queryTerms = extractContextTerms(query);
        if (queryTerms.isEmpty()) {
            return truncate(content, MAX_RAG_HIT_CONTENT_CHARS);
        }

        String[] sentences = content.split("(?<=[。！？；;.!?])\\s*");
        List<ScoredSentence> scoredSentences = new ArrayList<>();
        for (int i = 0; i < sentences.length; i++) {
            String sentence = sentences[i].trim();
            if (sentence.isBlank()) {
                continue;
            }
            scoredSentences.add(new ScoredSentence(i, sentence, sentenceScore(sentence, queryTerms)));
        }

        scoredSentences = scoredSentences.stream()
                .sorted(Comparator.comparingDouble(ScoredSentence::score).reversed())
                .limit(4)
                .sorted(Comparator.comparingInt(ScoredSentence::index))
                .toList();

        StringBuilder snippet = new StringBuilder();
        for (ScoredSentence sentence : scoredSentences) {
            if (snippet.length() + sentence.text().length() + 1 > MAX_RAG_HIT_CONTENT_CHARS) {
                break;
            }
            if (!snippet.isEmpty()) {
                snippet.append(' ');
            }
            snippet.append(sentence.text());
        }

        return snippet.isEmpty() ? truncate(content, MAX_RAG_HIT_CONTENT_CHARS) : snippet.toString();
    }

    private double sentenceScore(String sentence, Set<String> queryTerms) {
        String normalizedSentence = sentence.toLowerCase();
        long hits = queryTerms.stream().filter(normalizedSentence::contains).count();
        return hits / (double) queryTerms.size();
    }

    private Set<String> extractContextTerms(String query) {
        Set<String> terms = new LinkedHashSet<>();
        if (query == null) {
            return terms;
        }
        String normalized = query.toLowerCase().replaceAll("\\s+", " ").trim();
        for (String token : normalized.split("\\s+")) {
            if (token.length() >= 2) {
                terms.add(token);
            }
        }
        for (String keyword : List.of(
                "x1 pro", "x1", "y2", "t8", "无线充电", "反向无线", "有线快充", "防水",
                "防尘", "浸泡", "海水", "温泉", "潜水", "屏幕", "刷新率", "nfc",
                "退货", "换货", "保修", "促销", "优惠", "补贴", "赠送", "qi"
        )) {
            if (normalized.contains(keyword)) {
                terms.add(keyword);
            }
        }
        return terms;
    }

    private String renderKnowledgeHit(KnowledgeSearchHit hit, int sourceIndex, String content) {
        return "[来源" + sourceIndex + "] [category=" + hit.category()
                + ", file=" + hit.fileName()
                + ", type=" + hit.fileType()
                + ", page=" + (hit.pageNumber() == null ? "unknown" : hit.pageNumber())
                + ", score=" + hit.score()
                + "]\n" + content;
    }

    private String normalizeKnowledgeContent(String content) {
        if (content == null) {
            return "";
        }
        return content.replaceAll("\\s+", " ").trim();
    }

    private String truncate(String content, int maxChars) {
        if (content.length() <= maxChars) {
            return content;
        }
        return content.substring(0, Math.max(0, maxChars - 3)) + "...";
    }

    private record ScoredSentence(int index, String text, double score) {
    }

    private String buildAnswerSystemPrompt(Object toolResult) {
        try {
            return """
                    You are a Chinese ecommerce customer service assistant.
                    You have received trusted business data or knowledge data from backend services.
                    You must answer mainly based on that retrieved result.

                    Rules:
                    1. Reply in Simplified Chinese.
                    2. If tool call succeeds, answer based on backend data and do not invent facts.
                    3. If tool call fails, explain the reason clearly and suggest the next step.
                    4. Keep the tone polite, concise, and natural.
                    5. If the result is an order query, summarize order status, delivery progress, ETA, cancelability, or refundability clearly.
                    6. If the result is knowledge retrieval, summarize the matched knowledge content directly and explicitly say when the knowledge source mentions or does not mention a feature.

                    Tool result:
                    """ + objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(toolResult);
        } catch (Exception e) {
            return """
                    You are a Chinese ecommerce customer service assistant.
                    Reply based on backend tool result and do not invent product facts.
                    """;
        }
    }

    private String buildOrderAnswer(OrderToolResult result) {
        if (!result.success()) {
            return result.message();
        }

        return switch (result.action()) {
            case "queryOrder" -> summarizeOrderQuery(result.data());
            case "cancelOrder" -> summarizeOrderCancel(result.data());
            case "requestRefund" -> summarizeOrderRefund(result.data());
            default -> result.message();
        };
    }

    private String summarizeOrderQuery(Object data) {
        if (!(data instanceof List<?> rows) || rows.isEmpty()) {
            return "暂时没有查到您的订单信息，请确认是否已经登录，或者稍后再试。";
        }

        Object first = rows.get(0);
        if (!(first instanceof OrderSummaryDTO order)) {
            return "已经查到订单，但结果格式异常，请稍后再试。";
        }

        StringBuilder answer = new StringBuilder();
        answer.append("我帮您查到了最近的一笔订单：")
                .append(order.productName())
                .append("，订单号 ").append(order.orderNo()).append("。");

        if ("SHIPPED".equals(order.orderStatus()) || "IN_TRANSIT".equals(order.deliveryStatus())) {
            answer.append(" 当前已发货");
            if (order.logisticsNo() != null && !order.logisticsNo().isBlank()) {
                answer.append("，物流单号是 ").append(order.logisticsNo());
            }
            if (order.estimatedDeliveryTime() != null) {
                answer.append("，预计送达时间是 ")
                        .append(order.estimatedDeliveryTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            }
            answer.append("。");
            return answer.toString();
        }

        if ("PAID".equals(order.orderStatus())) {
            answer.append(" 当前已经付款，但还没有发货。");
            return answer.toString();
        }

        answer.append(" 当前订单状态是 ").append(order.orderStatus()).append("。");
        return answer.toString();
    }

    private String summarizeOrderCancel(Object data) {
        if (data instanceof OrderSummaryDTO order) {
            return "订单 " + order.orderNo() + " 已为您取消，当前状态是 " + order.orderStatus() + "。";
        }
        return "订单已取消。";
    }

    private String summarizeOrderRefund(Object data) {
        if (data instanceof OrderSummaryDTO order) {
            return "订单 " + order.orderNo() + " 的退款申请已经提交，当前退款状态是 " + order.refundStatus() + "。";
        }
        return "退款申请已提交。";
    }

    private String buildCheckoutAnswer(CheckoutToolResult result) {
        if (!result.success()) {
            return result.message();
        }
        if (result.data() instanceof OrderSummaryDTO order) {
            return "已经为您创建订单，订单号是 " + order.orderNo() + "，商品是 " + order.productName()
                    + "，数量 " + order.quantity() + "，应付金额 " + order.payAmount()
                    + " 元。当前状态是 " + order.orderStatus() + "，您可以继续发我“支付订单 " + order.orderNo() + "”。";
        }
        return result.message();
    }

    private String buildPaymentAnswer(PaymentToolResult result) {
        if (!result.success()) {
            return result.message();
        }
        if (result.data() instanceof OrderSummaryDTO order) {
            return "订单 " + order.orderNo() + " 已支付成功，当前状态是 " + order.orderStatus() + "。";
        }
        return result.message();
    }

    private String buildStockAnswer(StockToolResult result) {
        if (!result.success()) {
            return result.message();
        }
        if (result.data() instanceof StockSummaryDTO stock) {
            return stock.productName() + " 当前库存还有 " + stock.stock() + " 件，价格是 " + stock.price() + " 元。";
        }
        return result.message();
    }

    private String buildKnowledgeAnswer(KnowledgeToolResult result) {
        if (!result.success()) {
            return result.message();
        }

        if (!(result.data() instanceof List<?> rows) || rows.isEmpty()) {
            return "我暂时没有检索到相关的商品知识资料，建议换个说法再试，或者告诉我更具体的商品名称。";
        }

        Object first = rows.get(0);
        if (!(first instanceof KnowledgeSearchHit document)) {
            return result.message();
        }

        return document.content();
    }

    public record AgentChatResult(String answer, List<KnowledgeSource> sources) {
    }

    public record AgentStreamResult(Flux<String> stream, List<KnowledgeSource> sources) {
    }

    private record KnowledgeContext(String context, List<KnowledgeSource> sources) {
    }

    private record ChatPipelineResult(
            String finalAnswer,
            Flux<String> stream,
            List<KnowledgeSource> sources
    ) {
    }
}
