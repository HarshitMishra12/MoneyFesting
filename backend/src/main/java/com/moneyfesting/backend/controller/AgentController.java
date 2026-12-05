package com.moneyfesting.backend.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.moneyfesting.backend.agent.AgentService;
import com.moneyfesting.backend.agent.ChatMessage;
import com.moneyfesting.backend.exception.ApiException;
import com.moneyfesting.backend.security.CurrentUser;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    public record ChatRequest(List<ChatMessage> messages) {}

    private final AgentService agent;

    public AgentController(AgentService agent) {
        this.agent = agent;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return agent.status();
    }

    /** Streams the agent's thoughts, tool steps, order proposals and final answer as Server-Sent Events. */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(Authentication auth, @RequestBody ChatRequest req) {
        Long userId = CurrentUser.id(auth);
        List<ChatMessage> history = clean(req == null ? null : req.messages());

        SseEmitter emitter = new SseEmitter(180_000L);
        EXECUTOR.execute(() -> {
            try {
                agent.run(userId, history, (name, data) -> {
                    try {
                        emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
                    } catch (IOException e) {
                        throw new IllegalStateException("client disconnected", e);
                    }
                });
                emitter.send(SseEmitter.event().name("done").data("{}", MediaType.APPLICATION_JSON));
                emitter.complete();
            } catch (Exception e) {
                log.debug("Agent stream ended: {}", e.getMessage());
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data(Map.of("message", "The assistant hit a problem. Please try again."), MediaType.APPLICATION_JSON));
                } catch (Exception ignored) { }
                emitter.complete();
            }
        });
        return emitter;
    }

    /** Keep only plain user/assistant text, the last 16 turns, always ending on a user message. */
    private List<ChatMessage> clean(List<ChatMessage> in) {
        if (in == null || in.isEmpty()) throw ApiException.badRequest("Say something first");
        List<ChatMessage> out = new ArrayList<>();
        for (ChatMessage m : in) {
            if (m == null || m.content() == null || m.content().isBlank()) continue;
            String role = "assistant".equals(m.role()) ? "assistant" : "user";
            String text = m.content().length() > 2000 ? m.content().substring(0, 2000) : m.content();
            out.add(new ChatMessage(role, text));
        }
        if (out.size() > 16) out = new ArrayList<>(out.subList(out.size() - 16, out.size()));
        while (!out.isEmpty() && !"user".equals(out.get(0).role())) out.remove(0);
        if (out.isEmpty() || !"user".equals(out.get(out.size() - 1).role())) {
            throw ApiException.badRequest("The last message must be from the user");
        }
        return out;
    }
}
