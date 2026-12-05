package com.moneyfesting.backend.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.moneyfesting.backend.dto.TradingDtos.OrderDto;
import com.moneyfesting.backend.dto.TradingDtos.OrderRequest;
import com.moneyfesting.backend.security.CurrentUser;
import com.moneyfesting.backend.service.TradingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final TradingService trading;

    public OrderController(TradingService trading) {
        this.trading = trading;
    }

    @GetMapping
    public List<OrderDto> list(Authentication auth) {
        return trading.listOrders(CurrentUser.id(auth));
    }

    @PostMapping
    public OrderDto place(Authentication auth, @Valid @RequestBody OrderRequest req) {
        return trading.placeOrder(CurrentUser.id(auth), req);
    }

    @DeleteMapping("/{id}")
    public OrderDto cancel(Authentication auth, @PathVariable Long id) {
        return trading.cancelOrder(CurrentUser.id(auth), id);
    }
}
