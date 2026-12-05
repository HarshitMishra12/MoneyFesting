package com.moneyfesting.backend.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;

/** Intraday (MIS) position for one trading day. */
@Entity
@Table(name = "trade_positions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "symbol", "trade_date"}))
public class TradePosition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal avgPrice;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal realizedPnl = BigDecimal.ZERO;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    public TradePosition() {}

    public TradePosition(Long userId, String symbol, LocalDate tradeDate) {
        this.userId = userId;
        this.symbol = symbol;
        this.tradeDate = tradeDate;
        this.avgPrice = BigDecimal.ZERO;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getAvgPrice() { return avgPrice; }
    public void setAvgPrice(BigDecimal avgPrice) { this.avgPrice = avgPrice; }
    public BigDecimal getRealizedPnl() { return realizedPnl; }
    public void setRealizedPnl(BigDecimal realizedPnl) { this.realizedPnl = realizedPnl; }
    public LocalDate getTradeDate() { return tradeDate; }
}
