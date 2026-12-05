package com.moneyfesting.backend.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.model.Account;
import com.moneyfesting.backend.model.FundTransaction;
import com.moneyfesting.backend.model.WatchlistItem;
import com.moneyfesting.backend.repository.AccountRepository;
import com.moneyfesting.backend.repository.FundTransactionRepository;
import com.moneyfesting.backend.repository.WatchlistRepository;

@Service
public class AccountService {

    /** Every new trader starts with ₹10,00,000 of virtual cash. */
    public static final BigDecimal STARTING_BALANCE = new BigDecimal("1000000.00");

    private final AccountRepository accounts;
    private final FundTransactionRepository fundTxs;
    private final WatchlistRepository watchlist;

    public AccountService(AccountRepository accounts, FundTransactionRepository fundTxs,
                          WatchlistRepository watchlist) {
        this.accounts = accounts;
        this.fundTxs = fundTxs;
        this.watchlist = watchlist;
    }

    /** Creates the account (and a starter watchlist) the first time a user is seen. */
    @Transactional
    public Account getOrCreate(Long userId) {
        return accounts.findByUserId(userId).orElseGet(() -> {
            Account a = accounts.save(new Account(userId, STARTING_BALANCE));
            fundTxs.save(new FundTransaction(userId, "INITIAL", STARTING_BALANCE, STARTING_BALANCE));
            for (String symbol : MarketService.DEFAULT_WATCHLIST) {
                watchlist.save(new WatchlistItem(userId, symbol));
            }
            return a;
        });
    }
}
