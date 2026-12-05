package com.moneyfesting.backend.model;

import java.math.BigDecimal;

import jakarta.persistence.*;

/** Virtual trading account (funds) – one per user. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    /** Total virtual money added minus withdrawn – the base for overall return. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal netDeposits = BigDecimal.ZERO;

    public Account() {}

    public Account(Long userId, BigDecimal balance) {
        this.userId = userId;
        this.balance = balance;
        this.netDeposits = balance;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public BigDecimal getNetDeposits() { return netDeposits; }
    public void setNetDeposits(BigDecimal netDeposits) { this.netDeposits = netDeposits; }
}
