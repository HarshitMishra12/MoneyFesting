package com.moneyfesting.backend.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.moneyfesting.backend.dto.TradingDtos.HoldingDto;
import com.moneyfesting.backend.dto.TradingDtos.PnlSummary;
import com.moneyfesting.backend.dto.TradingDtos.PortfolioSummary;
import com.moneyfesting.backend.dto.TradingDtos.PositionDto;
import com.moneyfesting.backend.security.CurrentUser;
import com.moneyfesting.backend.service.PortfolioService;

@RestController
@RequestMapping("/api")
public class PortfolioController {

    private final PortfolioService portfolio;

    public PortfolioController(PortfolioService portfolio) {
        this.portfolio = portfolio;
    }

    @GetMapping("/holdings")
    public List<HoldingDto> holdings(Authentication auth) {
        return portfolio.holdings(CurrentUser.id(auth));
    }

    @GetMapping("/positions")
    public List<PositionDto> positions(Authentication auth) {
        return portfolio.positions(CurrentUser.id(auth));
    }

    @GetMapping("/portfolio")
    public PortfolioSummary summary(Authentication auth) {
        return portfolio.summary(CurrentUser.id(auth));
    }

    @GetMapping("/pnl")
    public PnlSummary pnl(Authentication auth) {
        return portfolio.pnl(CurrentUser.id(auth));
    }
}
