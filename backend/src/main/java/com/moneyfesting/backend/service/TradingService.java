package com.moneyfesting.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moneyfesting.backend.dto.TradingDtos.OrderDto;
import com.moneyfesting.backend.dto.TradingDtos.OrderRequest;
import com.moneyfesting.backend.exception.ApiException;
import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.Quote;
import com.moneyfesting.backend.model.Account;
import com.moneyfesting.backend.model.Holding;
import com.moneyfesting.backend.model.OrderStatus;
import com.moneyfesting.backend.model.OrderType;
import com.moneyfesting.backend.model.PnlEntry;
import com.moneyfesting.backend.model.ProductType;
import com.moneyfesting.backend.model.Side;
import com.moneyfesting.backend.model.TradeOrder;
import com.moneyfesting.backend.model.TradePosition;
import com.moneyfesting.backend.repository.AccountRepository;
import com.moneyfesting.backend.repository.HoldingRepository;
import com.moneyfesting.backend.repository.PnlEntryRepository;
import com.moneyfesting.backend.repository.TradeOrderRepository;
import com.moneyfesting.backend.repository.TradePositionRepository;
import com.moneyfesting.backend.util.Num;

/**
 * The paper-trading engine: places orders, fills them against the simulated market and keeps
 * cash, holdings, intraday positions and realized P&L consistent. Zero brokerage, no short selling.
 */
@Service
public class TradingService {

    private final MarketService market;
    private final AccountService accountService;
    private final AccountRepository accounts;
    private final HoldingRepository holdings;
    private final TradePositionRepository positions;
    private final TradeOrderRepository orders;
    private final PnlEntryRepository pnlEntries;

    public TradingService(MarketService market, AccountService accountService, AccountRepository accounts,
                          HoldingRepository holdings, TradePositionRepository positions,
                          TradeOrderRepository orders, PnlEntryRepository pnlEntries) {
        this.market = market;
        this.accountService = accountService;
        this.accounts = accounts;
        this.holdings = holdings;
        this.positions = positions;
        this.orders = orders;
        this.pnlEntries = pnlEntries;
    }

    // ------------------------------------------------------------------ place / cancel

    @Transactional
    public OrderDto placeOrder(Long userId, OrderRequest req) {
        Quote q = market.require(req.symbol());
        OrderType type = req.orderType() == null ? OrderType.MARKET : req.orderType();
        ProductType product = req.product() == null ? ProductType.CNC : req.product();

        TradeOrder o = new TradeOrder();
        o.setUserId(userId);
        o.setSymbol(q.symbol());
        o.setSide(req.side());
        o.setOrderType(type);
        o.setProduct(product);
        o.setQuantity(req.quantity());

        accountService.getOrCreate(userId);

        if (type == OrderType.LIMIT) {
            if (req.limitPrice() == null || req.limitPrice().signum() <= 0) {
                throw ApiException.badRequest("Enter a limit price greater than 0");
            }
            o.setLimitPrice(req.limitPrice().setScale(2, RoundingMode.HALF_UP));
        }

        Account acct = accounts.lockByUserId(userId).orElseThrow();

        boolean fillNow = type == OrderType.MARKET
                || (req.side() == Side.BUY ? q.ltp() <= o.getLimitPrice().doubleValue()
                                           : q.ltp() >= o.getLimitPrice().doubleValue());

        if (fillNow) {
            execute(o, acct, q.ltp(), today());
        } else {
            String why = precheckResting(o, acct);
            if (why != null) reject(o, why);   // otherwise stays PENDING until the price reaches the limit
        }
        return toDto(orders.save(o));
    }

    @Transactional
    public OrderDto cancelOrder(Long userId, Long orderId) {
        TradeOrder o = orders.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        if (o.getStatus() != OrderStatus.PENDING) {
            throw ApiException.badRequest("Only pending orders can be cancelled");
        }
        o.setStatus(OrderStatus.CANCELLED);
        return toDto(orders.save(o));
    }

    @Transactional(readOnly = true)
    public List<OrderDto> listOrders(Long userId) {
        return orders.findTop200ByUserIdOrderByCreatedAtDescIdDesc(userId).stream().map(this::toDto).toList();
    }

    // ------------------------------------------------------------------ background fills

    /** Called by the matching engine when a resting limit order's price is reached. */
    @Transactional
    public void fillPending(Long orderId, double price) {
        TradeOrder o = orders.findById(orderId).orElse(null);
        if (o == null || o.getStatus() != OrderStatus.PENDING) return;
        Account acct = accounts.lockByUserId(o.getUserId()).orElseThrow();
        execute(o, acct, price, today());
        orders.save(o);
    }

    /** Closes every open intraday position at the current price (runs daily at 15:20 IST). */
    @Transactional
    public int autoSquareOffAll() {
        int n = 0;
        for (TradePosition p : positions.findByQuantityGreaterThan(0)) {
            squareOff(p);
            n++;
        }
        return n;
    }

    /** Intraday positions left over from an earlier day are closed the next time the user looks. */
    @Transactional
    public void squareOffStale(Long userId) {
        for (TradePosition p : positions.findByUserIdAndQuantityGreaterThanAndTradeDateLessThan(
                userId, 0, today())) {
            squareOff(p);
        }
    }

    private void squareOff(TradePosition p) {
        Quote q = market.get(p.getSymbol());
        if (q == null) return;
        TradeOrder o = new TradeOrder();
        o.setUserId(p.getUserId());
        o.setSymbol(p.getSymbol());
        o.setSide(Side.SELL);
        o.setOrderType(OrderType.MARKET);
        o.setProduct(ProductType.MIS);
        o.setQuantity(p.getQuantity());
        Account acct = accounts.lockByUserId(p.getUserId()).orElseThrow();
        execute(o, acct, q.ltp(), p.getTradeDate());
        orders.save(o);
    }

    // ------------------------------------------------------------------ core execution

    private String precheckResting(TradeOrder o, Account acct) {
        BigDecimal limit = o.getLimitPrice();
        if (o.getSide() == Side.BUY) {
            BigDecimal need = limit.multiply(BigDecimal.valueOf(o.getQuantity()));
            if (acct.getBalance().compareTo(need) < 0) {
                return "Insufficient funds: need " + Num.inr(Num.r2(need)) + ", available "
                        + Num.inr(Num.r2(acct.getBalance()));
            }
            return null;
        }
        return sellAvailabilityProblem(o, today());
    }

    private String sellAvailabilityProblem(TradeOrder o, LocalDate tradeDate) {
        if (o.getProduct() == ProductType.CNC) {
            int have = holdings.findByUserIdAndSymbol(o.getUserId(), o.getSymbol()).map(Holding::getQuantity).orElse(0);
            return have >= o.getQuantity() ? null
                    : "Insufficient holdings: you own " + have + " " + o.getSymbol() + ", tried to sell " + o.getQuantity();
        }
        int have = positions.findByUserIdAndSymbolAndTradeDate(o.getUserId(), o.getSymbol(), tradeDate)
                .map(TradePosition::getQuantity).orElse(0);
        return have >= o.getQuantity() ? null
                : "No open intraday position to sell (" + have + " held). Short selling isn't supported.";
    }

    /** Fills the order at {@code price}, or marks it REJECTED with a reason. Caller holds the account lock. */
    private void execute(TradeOrder o, Account acct, double price, LocalDate tradeDate) {
        BigDecimal px = Num.money(price);
        BigDecimal qty = BigDecimal.valueOf(o.getQuantity());
        BigDecimal value = px.multiply(qty);
        Long userId = o.getUserId();

        if (o.getSide() == Side.BUY) {
            if (acct.getBalance().compareTo(value) < 0) {
                reject(o, "Insufficient funds: need " + Num.inr(Num.r2(value)) + ", available "
                        + Num.inr(Num.r2(acct.getBalance())));
                return;
            }
            acct.setBalance(acct.getBalance().subtract(value));

            if (o.getProduct() == ProductType.CNC) {
                Holding h = holdings.findByUserIdAndSymbol(userId, o.getSymbol())
                        .orElseGet(() -> new Holding(userId, o.getSymbol(), 0, BigDecimal.ZERO));
                h.setAvgPrice(weightedAvg(h.getAvgPrice(), h.getQuantity(), px, o.getQuantity()));
                h.setQuantity(h.getQuantity() + o.getQuantity());
                holdings.save(h);
            } else {
                TradePosition p = positions.findByUserIdAndSymbolAndTradeDate(userId, o.getSymbol(), tradeDate)
                        .orElseGet(() -> new TradePosition(userId, o.getSymbol(), tradeDate));
                p.setAvgPrice(weightedAvg(p.getAvgPrice(), p.getQuantity(), px, o.getQuantity()));
                p.setQuantity(p.getQuantity() + o.getQuantity());
                positions.save(p);
            }
        } else {
            String problem = sellAvailabilityProblem(o, tradeDate);
            if (problem != null) {
                reject(o, problem);
                return;
            }
            BigDecimal buyAvg;
            if (o.getProduct() == ProductType.CNC) {
                Holding h = holdings.findByUserIdAndSymbol(userId, o.getSymbol()).orElseThrow();
                buyAvg = h.getAvgPrice();
                int left = h.getQuantity() - o.getQuantity();
                if (left == 0) holdings.delete(h);
                else { h.setQuantity(left); holdings.save(h); }
            } else {
                TradePosition p = positions.findByUserIdAndSymbolAndTradeDate(userId, o.getSymbol(), tradeDate).orElseThrow();
                buyAvg = p.getAvgPrice();
                BigDecimal realized = px.subtract(buyAvg).multiply(qty).setScale(2, RoundingMode.HALF_UP);
                p.setRealizedPnl(p.getRealizedPnl().add(realized));
                p.setQuantity(p.getQuantity() - o.getQuantity());
                if (p.getQuantity() == 0) p.setAvgPrice(BigDecimal.ZERO);
                positions.save(p);
            }
            BigDecimal pnl = px.subtract(buyAvg).multiply(qty).setScale(2, RoundingMode.HALF_UP);
            pnlEntries.save(new PnlEntry(userId, o.getSymbol(), o.getProduct(), o.getQuantity(), buyAvg, px, pnl));
            acct.setBalance(acct.getBalance().add(value));
        }

        accounts.save(acct);
        o.setStatus(OrderStatus.EXECUTED);
        o.setExecutedPrice(px);
        o.setExecutedAt(Instant.now());
    }

    private void reject(TradeOrder o, String reason) {
        o.setStatus(OrderStatus.REJECTED);
        o.setRejectReason(reason.length() > 250 ? reason.substring(0, 250) : reason);
    }

    private BigDecimal weightedAvg(BigDecimal oldAvg, int oldQty, BigDecimal price, int addQty) {
        BigDecimal total = oldAvg.multiply(BigDecimal.valueOf(oldQty)).add(price.multiply(BigDecimal.valueOf(addQty)));
        return total.divide(BigDecimal.valueOf((long) oldQty + addQty), 4, RoundingMode.HALF_UP);
    }

    private static LocalDate today() {
        return LocalDate.now(MarketService.MARKET_ZONE);
    }

    private OrderDto toDto(TradeOrder o) {
        Quote q = market.get(o.getSymbol());
        return new OrderDto(o.getId(), o.getSymbol(), q == null ? o.getSymbol() : q.name(), o.getSide(),
                o.getOrderType(), o.getProduct(), o.getQuantity(), o.getLimitPrice(), o.getExecutedPrice(),
                o.getStatus(), o.getRejectReason(), o.getCreatedAt(), o.getExecutedAt());
    }
}
