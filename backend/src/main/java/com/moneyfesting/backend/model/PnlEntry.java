package com.moneyfesting.backend.model;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.*;

/** One realized profit/loss record, written every time shares are sold. */
@Entity
@Table(name = "pnl_entries", indexes = @Index(columnList = "user_id"))
public class PnlEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private ProductType product;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal buyAvg;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal sellPrice;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal pnl;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public PnlEntry() {}

    public PnlEntry(Long userId, String symbol, ProductType product, int quantity,
                    BigDecimal buyAvg, BigDecimal sellPrice, BigDecimal pnl) {
        this.userId = userId;
        this.symbol = symbol;
        this.product = product;
        this.quantity = quantity;
        this.buyAvg = buyAvg;
        this.sellPrice = sellPrice;
        this.pnl = pnl;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public ProductType getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public BigDecimal getBuyAvg() { return buyAvg; }
    public BigDecimal getSellPrice() { return sellPrice; }
    public BigDecimal getPnl() { return pnl; }
    public Instant getCreatedAt() { return createdAt; }
}
