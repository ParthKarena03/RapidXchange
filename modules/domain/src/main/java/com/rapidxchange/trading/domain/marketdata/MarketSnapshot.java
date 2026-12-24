package com.rapidxchange.trading.domain.marketdata;

import com.rapidxchange.trading.domain.Symbol;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Immutable point-in-time view of an instrument's market data, safe to share across threads. This
 * is the read model of the market-data side of CQRS, mirroring {@code OrderBookSnapshot}.
 *
 * @param stats rolling-window statistics
 * @param recentTrades trade tape, newest first
 * @param candles one-minute candles, oldest first
 * @param asOf wall-clock time of the most recent trade included (or the snapshot time if none)
 */
public record MarketSnapshot(
    MarketStats stats, List<TradeTick> recentTrades, List<Candle> candles, Instant asOf) {

  public MarketSnapshot {
    Objects.requireNonNull(stats, "stats");
    Objects.requireNonNull(asOf, "asOf");
    recentTrades = List.copyOf(Objects.requireNonNull(recentTrades, "recentTrades"));
    candles = List.copyOf(Objects.requireNonNull(candles, "candles"));
  }

  public Symbol symbol() {
    return stats.symbol();
  }

  public static MarketSnapshot empty(Symbol symbol) {
    return new MarketSnapshot(MarketStats.empty(symbol), List.of(), List.of(), Instant.now());
  }
}
