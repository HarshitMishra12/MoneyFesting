package com.moneyfesting.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.moneyfesting.backend.market.MarketSocketHandler;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MarketSocketHandler handler;

    public WebSocketConfig(MarketSocketHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // Prices are public (simulated) data, so no login is needed to watch the feed.
        registry.addHandler(handler, "/ws/market").setAllowedOriginPatterns("*");
    }
}
