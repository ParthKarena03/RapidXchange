package com.rapidxchange.adapter.rest.dto;

import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import com.rapidxchange.trading.domain.marketdata.MarketStats;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;

/**
 * REST representation of an instrument's trade-derived statistics over a rolling 24-hour window.
 *
 * <p>Prices are converted from ticks to {@link BigDecimal} at this boundary (ADR-006) with the
 * fixed multiplier of 100. Fields that need at least one trade ({@code lastPrice}, {@code
 * highPrice}, …) are {@code null} for a symbol that has not traded — distinct from a real zero.
 *
 * @param change last price minus window-open price, in currency units
 * @param changePercent {@code change} as a percentage of the window-open price
 * @param vwap volume-weighted average price over the window (4 decimal places)
 * @param volume total quantity traded in the window, in lots
 * @param tradeCount number of trades in the window
 * @param asOf time of the most recent trade included in these statistics
 */
public record MarketStatsResponse(
    String symbol,
    BigDecimal lastPrice,
    BigDecimal openPrice,
    BigDecimal highPrice,
    BigDecimal lowPrice,
    BigDecimal vwap,
    BigDecimal change,
    BigDecimal changePercent,
    long volume,
    int tradeCount,
    Instant asOf) {

  private static final BigDecimal TICK_DIVISOR = BigDecimal.valueOf(100);

  public static MarketStatsResponse from(MarketSnapshot snapshot) {
    MarketStats s = snapshot.stats();
    return new MarketStatsResponse(
        s.symbol().value(),
        toPrice(s.last()),
        toPrice(s.open()),
        toPrice(s.high()),
        toPrice(s.low()),
        s.vwapTicks().map(t -> t.divide(TICK_DIVISOR, 4, RoundingMode.HALF_UP)).orElse(null),
        s.changeTicks()
            .map(t -> BigDecimal.valueOf(t).divide(TICK_DIVISOR, 2, RoundingMode.UNNECESSARY))
            .orElse(null),
        s.changePercent().orElse(null),
        s.volumeLots(),
        s.tradeCount(),
        snapshot.asOf());
  }

  /** The answer for a symbol that has not traded: a valid, empty market — not an error. */
  public static MarketStatsResponse empty(String symbol) {
    return new MarketStatsResponse(
        symbol, null, null, null, null, null, null, null, 0, 0, Instant.now());
  }

  private static BigDecimal toPrice(Optional<Price> price) {
    return price
        .map(p -> BigDecimal.valueOf(p.ticks()).divide(TICK_DIVISOR, 2, RoundingMode.UNNECESSARY))
        .orElse(null);
  }
}
