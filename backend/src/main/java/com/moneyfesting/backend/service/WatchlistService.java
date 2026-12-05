package com.moneyfesting.backend.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moneyfesting.backend.dto.MarketDtos.QuoteDto;
import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.Quote;
import com.moneyfesting.backend.model.WatchlistItem;
import com.moneyfesting.backend.repository.WatchlistRepository;

@Service
public class WatchlistService {

    private static final int MAX_ITEMS = 50;

    private final WatchlistRepository repo;
    private final MarketService market;
    private final AccountService accountService;

    public WatchlistService(WatchlistRepository repo, MarketService market, AccountService accountService) {
        this.repo = repo;
        this.market = market;
        this.accountService = accountService;
    }

    @Transactional
    public List<QuoteDto> list(Long userId) {
        accountService.getOrCreate(userId);
        return repo.findByUserIdOrderByIdAsc(userId).stream()
                .map(w -> market.get(w.getSymbol()))
                .filter(q -> q != null)
                .map(QuoteDto::from)
                .toList();
    }

    @Transactional
    public List<QuoteDto> add(Long userId, String symbol) {
        Quote q = market.require(symbol);
        accountService.getOrCreate(userId);
        if (repo.findByUserIdAndSymbol(userId, q.symbol()).isEmpty()) {
            if (repo.findByUserIdOrderByIdAsc(userId).size() >= MAX_ITEMS) {
                throw com.moneyfesting.backend.exception.ApiException.badRequest("Watchlist is full (" + MAX_ITEMS + ")");
            }
            repo.save(new WatchlistItem(userId, q.symbol()));
        }
        return list(userId);
    }

    @Transactional
    public List<QuoteDto> remove(Long userId, String symbol) {
        repo.findByUserIdAndSymbol(userId, symbol.trim().toUpperCase()).ifPresent(repo::delete);
        return list(userId);
    }
}
