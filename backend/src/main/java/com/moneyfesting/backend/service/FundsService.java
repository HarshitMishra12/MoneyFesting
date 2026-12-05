package com.moneyfesting.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moneyfesting.backend.dto.TradingDtos.FundTxDto;
import com.moneyfesting.backend.dto.TradingDtos.FundsDto;
import com.moneyfesting.backend.exception.ApiException;
import com.moneyfesting.backend.model.Account;
import com.moneyfesting.backend.model.FundTransaction;
import com.moneyfesting.backend.repository.AccountRepository;
import com.moneyfesting.backend.repository.FundTransactionRepository;
import com.moneyfesting.backend.util.Num;

@Service
public class FundsService {

    private static final BigDecimal MAX_PER_TXN = new BigDecimal("10000000");

    private final AccountRepository accounts;
    private final FundTransactionRepository fundTxs;
    private final AccountService accountService;
    private final PortfolioService portfolio;

    public FundsService(AccountRepository accounts, FundTransactionRepository fundTxs,
                        AccountService accountService, PortfolioService portfolio) {
        this.accounts = accounts;
        this.fundTxs = fundTxs;
        this.accountService = accountService;
        this.portfolio = portfolio;
    }

    @Transactional
    public FundsDto get(Long userId) {
        Account a = accountService.getOrCreate(userId);
        var summary = portfolio.summary(userId);
        var txs = fundTxs.findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(t -> new FundTxDto(t.getId(), t.getType(), t.getAmount(), t.getBalanceAfter(), t.getCreatedAt()))
                .toList();
        return new FundsDto(Num.r2(a.getBalance()), Num.r2(a.getNetDeposits()),
                Num.r2(summary.holdingsValue() + summary.positionsValue()), summary.totalValue(), txs);
    }

    @Transactional
    public FundsDto add(Long userId, BigDecimal amount) {
        BigDecimal amt = check(amount);
        accountService.getOrCreate(userId);
        Account a = accounts.lockByUserId(userId).orElseThrow();
        a.setBalance(a.getBalance().add(amt));
        a.setNetDeposits(a.getNetDeposits().add(amt));
        fundTxs.save(new FundTransaction(userId, "DEPOSIT", amt, a.getBalance()));
        return get(userId);
    }

    @Transactional
    public FundsDto withdraw(Long userId, BigDecimal amount) {
        BigDecimal amt = check(amount);
        accountService.getOrCreate(userId);
        Account a = accounts.lockByUserId(userId).orElseThrow();
        if (a.getBalance().compareTo(amt) < 0) {
            throw ApiException.badRequest("Insufficient funds. Available: " + Num.inr(Num.r2(a.getBalance())));
        }
        a.setBalance(a.getBalance().subtract(amt));
        a.setNetDeposits(a.getNetDeposits().subtract(amt));
        fundTxs.save(new FundTransaction(userId, "WITHDRAW", amt, a.getBalance()));
        return get(userId);
    }

    private BigDecimal check(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) throw ApiException.badRequest("Enter an amount greater than 0");
        if (amount.compareTo(MAX_PER_TXN) > 0) throw ApiException.badRequest("Maximum ₹1,00,00,000 per transaction");
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
