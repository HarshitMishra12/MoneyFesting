package com.moneyfesting.backend.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.moneyfesting.backend.model.TradePosition;

public interface TradePositionRepository extends JpaRepository<TradePosition, Long> {
    List<TradePosition> findByUserIdAndTradeDate(Long userId, LocalDate tradeDate);
    Optional<TradePosition> findByUserIdAndSymbolAndTradeDate(Long userId, String symbol, LocalDate tradeDate);
    List<TradePosition> findByUserIdAndQuantityGreaterThanAndTradeDateLessThan(Long userId, int qty, LocalDate date);
    List<TradePosition> findByQuantityGreaterThan(int qty);
}
