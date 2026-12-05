package com.moneyfesting.backend.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.moneyfesting.backend.dto.TradingDtos.FundRequest;
import com.moneyfesting.backend.dto.TradingDtos.FundsDto;
import com.moneyfesting.backend.security.CurrentUser;
import com.moneyfesting.backend.service.FundsService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/funds")
public class FundsController {

    private final FundsService funds;

    public FundsController(FundsService funds) {
        this.funds = funds;
    }

    @GetMapping
    public FundsDto get(Authentication auth) {
        return funds.get(CurrentUser.id(auth));
    }

    @PostMapping("/add")
    public FundsDto add(Authentication auth, @Valid @RequestBody FundRequest req) {
        return funds.add(CurrentUser.id(auth), req.amount());
    }

    @PostMapping("/withdraw")
    public FundsDto withdraw(Authentication auth, @Valid @RequestBody FundRequest req) {
        return funds.withdraw(CurrentUser.id(auth), req.amount());
    }
}
