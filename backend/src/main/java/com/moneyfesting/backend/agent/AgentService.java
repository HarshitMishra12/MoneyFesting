package com.moneyfesting.backend.agent;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * The agent loop. Claude is given tools, decides which to call, sees the results, and repeats until
 * it can answer (plan -> act -> observe -> answer). Each step is streamed to the UI as it happens.
 * Without an API key (or if the API fails) the offline {@link LocalAgent} answers instead.
 */
@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);
    private static final int MAX_ROUNDS = 6;

    static final String SYSTEM_PROMPT = """
            You are MoneyFesting AI, an agentic trading copilot inside a PAPER-trading app: prices are simulated and the money is virtual.
            Always use your tools to look at the user's real portfolio and the market before answering - never guess numbers.
            Call several tools when the question needs it (for example portfolio + risk + a quote before suggesting a trade).
            You cannot place orders. To suggest a trade, call propose_order; the user then confirms it with a button in the UI.
            Never say an order was placed or executed.
            Be concise (under about 170 words). Use the rupee sign and Indian digit grouping (e.g. ₹12,34,567). Short bullet points are fine; no markdown headers or tables.
            When you recommend something, add a brief note that this is simulated learning and not financial advice.
            Stay on topic: this app, the user's portfolio, trading concepts and the simulated market.""";

    private final AgentTools tools;
    private final LocalAgent local;
    private final ObjectMapper mapper;
    private final RestClient http;
    private final String apiKey;
    private final String model;

    public AgentService(AgentTools tools, LocalAgent local, ObjectMapper mapper,
                        @Value("${ai.anthropic.api-key:${ANTHROPIC_API_KEY:}}") String apiKey,
                        @Value("${ai.anthropic.model:claude-sonnet-5-5}") String model,
                        @Value("${ai.anthropic.base-url:https://api.anthropic.com}") String baseUrl) {
        this.tools = tools;
        this.local = local;
        this.mapper = mapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(90));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public boolean claudeEnabled() { return !apiKey.isEmpty(); }

    public Map<String, Object> status() {
        return Map.of("mode", claudeEnabled() ? "claude" : "local", "model", claudeEnabled() ? model : "offline-analyst");
    }

    public void run(Long userId, List<ChatMessage> history, AgentEmitter out) {
        String lastUser = history.isEmpty() ? "" : history.get(history.size() - 1).content();

        if (!claudeEnabled()) {
            out.event("mode", status());
            local.run(userId, lastUser, out);
            return;
        }

        out.event("mode", status());
        try {
            runClaude(userId, history, out);
        } catch (Exception e) {
            log.warn("Claude call failed, falling back to the offline analyst: {}", e.getMessage());
            out.event("mode", Map.of("mode", "local", "model", "offline-analyst",
                    "note", "Claude is unreachable right now - using the offline analyst."));
            local.run(userId, lastUser, out);
        }
    }

    private void runClaude(Long userId, List<ChatMessage> history, AgentEmitter out) throws Exception {
        ArrayNode messages = mapper.createArrayNode();
        for (ChatMessage m : history) {
            messages.add(mapper.createObjectNode().put("role", m.role()).put("content", m.content()));
        }
        JsonNode toolSchemas = mapper.valueToTree(tools.schemas());

        for (int round = 0; round < MAX_ROUNDS; round++) {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", model);
            body.put("max_tokens", 1500);
            body.put("system", SYSTEM_PROMPT);
            body.set("tools", toolSchemas);
            body.set("messages", messages);

            JsonNode resp = http.post().uri("/v1/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("content-type", "application/json")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            JsonNode content = resp.path("content");
            messages.add(mapper.createObjectNode().put("role", "assistant").set("content", content));

            StringBuilder text = new StringBuilder();
            ArrayNode toolResults = mapper.createArrayNode();
            boolean usedTool = false;

            for (JsonNode block : content) {
                String type = block.path("type").asText();
                if ("text".equals(type)) {
                    text.append(block.path("text").asText());
                } else if ("tool_use".equals(type)) {
                    usedTool = true;
                    if (!text.isEmpty()) {
                        out.event("thought", Map.of("text", text.toString().trim()));
                        text.setLength(0);
                    }
                    ToolResult r = tools.run(userId, shortId(), block.path("name").asText(),
                            block.path("input"), out, 0);
                    toolResults.add(mapper.createObjectNode()
                            .put("type", "tool_result")
                            .put("tool_use_id", block.path("id").asText())
                            .put("content", mapper.writeValueAsString(r.data())));
                }
            }

            if (!usedTool || !"tool_use".equals(resp.path("stop_reason").asText())) {
                String answer = text.toString().trim();
                out.event("message", Map.of("text", answer.isEmpty() ? "I couldn't produce an answer - please try again." : answer));
                return;
            }
            messages.add(mapper.createObjectNode().put("role", "user").set("content", toolResults));
        }
        out.event("message", Map.of("text", "I looked at a lot of data but ran out of steps. Try a more specific question."));
    }

    private static String shortId() { return UUID.randomUUID().toString().substring(0, 8); }
}
