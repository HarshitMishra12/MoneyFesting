package com.moneyfesting.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moneyfesting.backend.dto.TradingDtos.*;
import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.Quote;
import com.moneyfesting.backend.model.Account;
import com.moneyfesting.backend.model.PnlEntry;
import com.moneyfesting.backend.model.ProductType;
import com.moneyfesting.backend.repository.HoldingRepository;
import com.moneyfesting.backend.repository.PnlEntryRepository;
import com.moneyfesting.backend.repository.TradePositionRepository;

import static com.moneyfesting.backend.util.Num.r2;

/** Read-side views: holdings, positions, portfolio summary and profit & loss. */
@Service
public class PortfolioService {

    private final MarketService market;
    private final AccountService accountService;
    private final TradingService trading;
    private final HoldingRepository holdings;
    private final TradePositionRepository positions;
    private final PnlEntryRepository pnlEntries;

    public PortfolioService(MarketService market, AccountService accountService, TradingService trading,
                            HoldingRepository holdings, TradePositionRepository positions,
                            PnlEntryRepository pnlEntries) {
        this.market = market;
        this.accountService = accountService;
        this.trading = trading;
        this.holdings = holdings;
        this.positions = positions;
        this.pnlEntries = pnlEntries;
    }

    @Transactional
    public List<HoldingDto> holdings(Long userId) {
        List<HoldingDto> out = new ArrayList<>();
        for (var h : holdings.findByUserId(userId)) {
            Quote q = market.require(h.getSymbol());
            double avg = h.getAvgPrice().doubleValue();
            double invested = avg * h.getQuantity();
            double current = q.ltp() * h.getQuantity();
            double pnl = current - invested;
            double day = (q.ltp() - q.prevClose()) * h.getQuantity();
            out.add(new HoldingDto(q.symbol(), q.name(), q.sector(), h.getQuantity(), r2(avg), q.ltp(),
                    r2(invested), r2(current), r2(pnl), invested == 0 ? 0 : r2(pnl / invested * 100),
                    r2(day), q.prevClose() == 0 ? 0 : r2(q.changePct())));
        }
        out.sort(Comparator.comparing(HoldingDto::symbol));
        return out;
    }

    @Transactional
    public List<PositionDto> positions(Long userId) {
        trading.squareOffStale(userId);
        List<PositionDto> out = new ArrayList<>();
        for (var p : positions.findByUserIdAndTradeDate(userId, today())) {
            Quote q = market.require(p.getSymbol());
            double avg = p.getAvgPrice().doubleValue();
            double unrealized = p.getQuantity() == 0 ? 0 : (q.ltp() - avg) * p.getQuantity();
            double realized = p.getRealizedPnl().doubleValue();
            out.add(new PositionDto(q.symbol(), q.name(), ProductType.MIS, p.getQuantity(), r2(avg), q.ltp(),
                    r2(unrealized), r2(realized), r2(unrealized + realized), r2(q.ltp() * p.getQuantity()),
                    p.getTradeDate()));
        }
        out.sort(Comparator.comparing(PositionDto::symbol));
        return out;
    }

    @Transactional
    public PortfolioSummary summary(Long userId) {
        Account acct = accountService.getOrCreate(userId);
        List<HoldingDto> hs = holdings(userId);
        List<PositionDto> ps = positions(userId);

        double cash = acct.getBalance().doubleValue();
        double holdingsValue = hs.stream().mapToDouble(HoldingDto::currentValue).sum();
        double positionsValue = ps.stream().mapToDouble(PositionDto::value).sum();
        double invested = hs.stream().mapToDouble(HoldingDto::invested).sum()
                + ps.stream().mapToDouble(p -> p.avgPrice() * p.quantity()).sum();
        double unrealized = hs.stream().mapToDouble(HoldingDto::pnl).sum()
                + ps.stream().mapToDouble(PositionDto::unrealizedPnl).sum();
        double dayPnl = hs.stream().mapToDouble(HoldingDto::dayChange).sum()
                + ps.stream().mapToDouble(PositionDto::totalPnl).sum();
        double realized = pnlEntries.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(PnlEntry::getPnl).mapToDouble(BigDecimal::doubleValue).sum();
        double total = cash + holdingsValue + positionsValue;
        double netDeposits = acct.getNetDeposits().doubleValue();
        double overall = total - netDeposits;

        Map<String, Double> byStock = new LinkedHashMap<>();
        Map<String, Double> bySector = new LinkedHashMap<>();
        byStock.put("Cash", cash);
        bySector.put("Cash", cash);
        for (HoldingDto h : hs) {
            byStock.merge(h.symbol(), h.currentValue(), Double::sum);
            bySector.merge(h.sector(), h.currentValue(), Double::sum);
        }
        for (PositionDto p : ps) {
            if (p.quantity() == 0) continue;
            byStock.merge(p.symbol(), p.value(), Double::sum);
            bySector.merge(market.require(p.symbol()).sector(), p.value(), Double::sum);
        }

        return new PortfolioSummary(r2(cash), r2(holdingsValue), r2(positionsValue), r2(total), r2(invested),
                r2(unrealized), invested == 0 ? 0 : r2(unrealized / invested * 100), r2(realized), r2(dayPnl),
                r2(netDeposits), r2(overall), netDeposits == 0 ? 0 : r2(overall / netDeposits * 100),
                hs.size(), (int) ps.stream().filter(p -> p.quantity() > 0).count(),
                allocation(byStock, total), allocation(bySector, total));
    }

    @Transactional(readOnly = true)
    public PnlSummary pnl(Long userId) {
        List<PnlEntry> list = pnlEntries.findByUserIdOrderByCreatedAtDescIdDesc(userId);
        double total = 0, today = 0, best = 0, worst = 0;
        int wins = 0, losses = 0;
        Map<String, double[]> perSymbol = new LinkedHashMap<>();
        LocalDate d = today();
        List<PnlEntryDto> entries = new ArrayList<>();

        for (PnlEntry e : list) {
            double pnl = e.getPnl().doubleValue();
            double cost = e.getBuyAvg().doubleValue() * e.getQuantity();
            total += pnl;
            if (e.getCreatedAt().atZone(MarketService.MARKET_ZONE).toLocalDate().equals(d)) today += pnl;
            if (pnl > 0) wins++; else if (pnl < 0) losses++;
            best = Math.max(best, pnl);
            worst = Math.min(worst, pnl);
            double[] agg = perSymbol.computeIfAbsent(e.getSymbol(), k -> new double[2]);
            agg[0] += pnl;
            agg[1] += 1;
            entries.add(new PnlEntryDto(e.getId(), e.getSymbol(), e.getProduct(), e.getQuantity(),
                    r2(e.getBuyAvg()), r2(e.getSellPrice()), r2(pnl), cost == 0 ? 0 : r2(pnl / cost * 100),
                    e.getCreatedAt()));
        }
        List<SymbolPnl> bySymbol = perSymbol.entrySet().stream()
                .map(en -> new SymbolPnl(en.getKey(), r2(en.getValue()[0]), (int) en.getValue()[1]))
                .sorted(Comparator.comparingDouble(SymbolPnl::pnl).reversed())
                .toList();
        int decided = wins + losses;
        return new PnlSummary(r2(total), r2(today), list.size(), wins, losses,
                decided == 0 ? 0 : r2(wins * 100.0 / decided), r2(best), r2(worst), bySymbol, entries);
    }

    private List<AllocationDto> allocation(Map<String, Double> values, double total) {
        return values.entrySet().stream()
                .filter(e -> e.getValue() > 0.005)
                .map(e -> new AllocationDto(e.getKey(), r2(e.getValue()), total == 0 ? 0 : r2(e.getValue() / total * 100)))
                .sorted(Comparator.comparingDouble(AllocationDto::value).reversed())
                .toList();
    }

    private static LocalDate today() {
        return LocalDate.now(MarketService.MARKET_ZONE);
    }
}
