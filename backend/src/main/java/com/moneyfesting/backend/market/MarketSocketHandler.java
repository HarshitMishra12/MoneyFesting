package com.moneyfesting.backend.market;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Pushes every price tick to all connected browsers over a plain WebSocket at /ws/market. */
@Component
public class MarketSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MarketSocketHandler.class);

    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    private final MarketService market;
    private final ObjectMapper mapper;

    public MarketSocketHandler(MarketService market, ObjectMapper mapper) {
        this.market = market;
        this.mapper = mapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, 5000, 256 * 1024);
        sessions.add(safe);
        send(safe, snapshot());   // first frame immediately, no waiting for the next tick
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.removeIf(s -> s.getId().equals(session.getId()));
    }

    @EventListener
    public void onTick(MarketTickEvent event) {
        if (sessions.isEmpty()) return;
        TextMessage msg = snapshot();
        for (WebSocketSession s : sessions) send(s, msg);
    }

    private TextMessage snapshot() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Quote q : market.all()) {
            rows.add(Map.of("s", q.symbol(), "p", q.ltp(), "c", q.change(), "cp", q.changePct(),
                    "h", q.high(), "l", q.low(), "v", q.volume()));
        }
        try {
            return new TextMessage(mapper.writeValueAsString(
                    Map.of("type", "tick", "ts", System.currentTimeMillis(), "quotes", rows)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private void send(WebSocketSession s, TextMessage msg) {
        try {
            if (s.isOpen()) s.sendMessage(msg);
        } catch (IOException | RuntimeException e) {
            log.debug("Dropping websocket session {}: {}", s.getId(), e.getMessage());
            sessions.remove(s);
            try { s.close(); } catch (IOException ignored) { }
        }
    }
}
