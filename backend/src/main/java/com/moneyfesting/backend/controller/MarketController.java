package com.moneyfesting.backend.controller;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.moneyfesting.backend.dto.MarketDtos.QuoteDto;
import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.Quote;

@RestController
@RequestMapping("/api/market")
public class MarketController {

    private final MarketService market;

    public MarketController(MarketService market) {
        this.market = market;
    }

    /** All stocks, optionally filtered by ?q= (matches symbol, name or sector). */
    @GetMapping("/stocks")
    public List<QuoteDto> stocks(@RequestParam(required = false) String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return market.all().stream()
                .filter(s -> needle.isEmpty()
                        || s.symbol().toLowerCase(Locale.ROOT).contains(needle)
                        || s.name().toLowerCase(Locale.ROOT).contains(needle)
                        || s.sector().toLowerCase(Locale.ROOT).contains(needle))
                .map(QuoteDto::from)
                .toList();
    }

    @GetMapping("/stocks/{symbol}")
    public QuoteDto stock(@PathVariable String symbol) {
        return QuoteDto.from(market.require(symbol));
    }

    /** range=live (recent ticks) | 1m | 3m (daily closes). */
    @GetMapping("/stocks/{symbol}/history")
    public List<?> history(@PathVariable String symbol, @RequestParam(defaultValue = "live") String range) {
        return switch (range.toLowerCase(Locale.ROOT)) {
            case "1m" -> market.daily(symbol, 22);
            case "3m" -> market.daily(symbol, 66);
            default -> market.require(symbol).tickHistory().stream()
                    .map(p -> Map.of("t", p.t(), "p", p.p()))
                    .toList();
        };
    }
}
