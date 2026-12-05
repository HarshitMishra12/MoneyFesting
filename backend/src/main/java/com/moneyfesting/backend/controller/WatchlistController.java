package com.moneyfesting.backend.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.moneyfesting.backend.dto.MarketDtos.QuoteDto;
import com.moneyfesting.backend.dto.MarketDtos.WatchlistRequest;
import com.moneyfesting.backend.security.CurrentUser;
import com.moneyfesting.backend.service.WatchlistService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/watchlist")
public class WatchlistController {

    private final WatchlistService service;

    public WatchlistController(WatchlistService service) {
        this.service = service;
    }

    @GetMapping
    public List<QuoteDto> list(Authentication auth) {
        return service.list(CurrentUser.id(auth));
    }

    @PostMapping
    public List<QuoteDto> add(Authentication auth, @Valid @RequestBody WatchlistRequest req) {
        return service.add(CurrentUser.id(auth), req.symbol());
    }

    @DeleteMapping("/{symbol}")
    public List<QuoteDto> remove(Authentication auth, @PathVariable String symbol) {
        return service.remove(CurrentUser.id(auth), symbol);
    }
}
