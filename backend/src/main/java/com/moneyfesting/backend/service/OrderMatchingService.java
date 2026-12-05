package com.moneyfesting.backend.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.MarketTickEvent;
import com.moneyfesting.backend.market.Quote;
import com.moneyfesting.backend.model.OrderStatus;
import com.moneyfesting.backend.model.Side;
import com.moneyfesting.backend.model.TradeOrder;
import com.moneyfesting.backend.repository.TradeOrderRepository;

/** Watches every price tick and fills resting limit orders whose price has been reached. */
@Service
public class OrderMatchingService {

    private static final Logger log = LoggerFactory.getLogger(OrderMatchingService.class);

    private final TradeOrderRepository orders;
    private final MarketService market;
    private final TradingService trading;

    public OrderMatchingService(TradeOrderRepository orders, MarketService market, TradingService trading) {
        this.orders = orders;
        this.market = market;
        this.trading = trading;
    }

    @EventListener
    public void onTick(MarketTickEvent event) {
        List<TradeOrder> pending = orders.findByStatus(OrderStatus.PENDING);
        for (TradeOrder o : pending) {
            Quote q = market.get(o.getSymbol());
            if (q == null || o.getLimitPrice() == null) continue;
            double limit = o.getLimitPrice().doubleValue();
            boolean hit = o.getSide() == Side.BUY ? q.ltp() <= limit : q.ltp() >= limit;
            if (hit) {
                try {
                    trading.fillPending(o.getId(), q.ltp());
                } catch (RuntimeException e) {
                    log.warn("Could not fill order {}: {}", o.getId(), e.getMessage());
                }
            }
        }
    }

    @Scheduled(cron = "0 20 15 * * *", zone = "Asia/Kolkata")
    public void squareOffIntraday() {
        int n = trading.autoSquareOffAll();
        if (n > 0) log.info("Auto square-off closed {} intraday positions", n);
    }
}
