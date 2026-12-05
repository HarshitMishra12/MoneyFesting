package com.moneyfesting.backend.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.moneyfesting.backend.model.OrderStatus;
import com.moneyfesting.backend.model.OrderType;
import com.moneyfesting.backend.model.ProductType;
import com.moneyfesting.backend.model.Side;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public final class TradingDtos {

    private TradingDtos() {}

    public record OrderRequest(
            @NotBlank String symbol,
            @NotNull Side side,
            OrderType orderType,
            ProductType product,
            @Min(1) @Max(100000) int quantity,
            BigDecimal limitPrice) {}

    public record OrderDto(Long id, String symbol, String name, Side side, OrderType orderType, ProductType product,
                           int quantity, BigDecimal limitPrice, BigDecimal executedPrice, OrderStatus status,
                           String rejectReason, Instant createdAt, Instant executedAt) {}

    public record HoldingDto(String symbol, String name, String sector, int quantity, double avgPrice, double ltp,
                             double invested, double currentValue, double pnl, double pnlPct,
                             double dayChange, double dayChangePct) {}

    public record PositionDto(String symbol, String name, ProductType product, int quantity, double avgPrice,
                              double ltp, double unrealizedPnl, double realizedPnl, double totalPnl, double value,
                              LocalDate tradeDate) {}

    public record AllocationDto(String label, double value, double pct) {}

    public record PortfolioSummary(double cash, double holdingsValue, double positionsValue, double totalValue,
                                   double invested, double unrealizedPnl, double unrealizedPct, double realizedPnl,
                                   double dayPnl, double netDeposits, double overallReturn, double overallReturnPct,
                                   int holdingsCount, int openPositions,
                                   List<AllocationDto> byStock, List<AllocationDto> bySector) {}

    public record PnlEntryDto(Long id, String symbol, ProductType product, int quantity, double buyAvg,
                              double sellPrice, double pnl, double pnlPct, Instant createdAt) {}

    public record SymbolPnl(String symbol, double pnl, int trades) {}

    public record PnlSummary(double totalRealized, double todayRealized, int trades, int wins, int losses,
                             double winRate, double bestTrade, double worstTrade,
                             List<SymbolPnl> bySymbol, List<PnlEntryDto> entries) {}

    public record FundRequest(@NotNull @Positive BigDecimal amount) {}

    public record FundTxDto(Long id, String type, BigDecimal amount, BigDecimal balanceAfter, Instant createdAt) {}

    public record FundsDto(double balance, double netDeposits, double investedValue, double totalValue,
                           List<FundTxDto> transactions) {}
}
