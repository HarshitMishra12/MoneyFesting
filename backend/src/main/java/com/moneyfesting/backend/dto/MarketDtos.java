package com.moneyfesting.backend.dto;

import com.moneyfesting.backend.market.Quote;

public final class MarketDtos {

    private MarketDtos() {}

    public record QuoteDto(String symbol, String name, String sector, double ltp, double open, double high,
                           double low, double prevClose, double change, double changePct, long volume) {

        public static QuoteDto from(Quote q) {
            return new QuoteDto(q.symbol(), q.name(), q.sector(), q.ltp(), q.open(), q.high(), q.low(),
                    q.prevClose(), q.change(), q.changePct(), q.volume());
        }
    }

    public record WatchlistRequest(@jakarta.validation.constraints.NotBlank String symbol) {}
}
