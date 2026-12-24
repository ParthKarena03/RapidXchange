package com.rapidxchange.trading.domain.marketdata;

import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Symbol;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;

/**
 * Trade-derived statistics for one instrument over the tracker's rolling window.
 *
 * <p>All prices stay in integer ticks (ADR-006). The only fractional values — VWAP and percentage
 * change — are produced as {@link BigDecimal}, never {@code double}.
 */
public record MarketStats(
    Symbol symbol,
    Optional<Price> last,
    Optional<Price> open,
    Optional<Price> high,
    Optional<Price> low,
    long volumeLots,
    long notionalTicks,
    int tradeCount) {

  public MarketStats {
    Objects.requireNonNull(symbol, "symbol");
    Objects.requireNonNull(last, "last");
    Objects.requireNonNull(open, "open");
    Objects.requireNonNull(high, "high");
    Objects.requireNonNull(low, "low");
  }

  public static MarketStats empty(Symbol symbol) {
    return new MarketStats(
        symbol, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 0, 0, 0);
  }

  /** Volume-weighted average price in ticks (4 decimal places), empty when nothing has traded. */
  public Optional<BigDecimal> vwapTicks() {
    if (volumeLots <= 0) return Optional.empty();
    return Optional.of(
        BigDecimal.valueOf(notionalTicks)
            .divide(BigDecimal.valueOf(volumeLots), 4, RoundingMode.HALF_UP));
  }

  /** Last minus open, in ticks. Empty when nothing has traded. */
  public Optional<Long> changeTicks() {
    if (last.isEmpty() || open.isEmpty()) return Optional.empty();
    return Optional.of(last.get().ticks() - open.get().ticks());
  }

  /** Percentage change from the window's open to the last price (2 decimal places). */
  public Optional<BigDecimal> changePercent() {
    if (last.isEmpty() || open.isEmpty()) return Optional.empty();
    BigDecimal delta = BigDecimal.valueOf(last.get().ticks() - open.get().ticks());
    return Optional.of(
        delta
            .multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(open.get().ticks()), 2, RoundingMode.HALF_UP));
  }

  public boolean hasTrades() {
    return tradeCount > 0;
  }
}
