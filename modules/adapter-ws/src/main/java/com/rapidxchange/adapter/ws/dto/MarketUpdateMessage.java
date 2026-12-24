package com.rapidxchange.adapter.ws.dto;

import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.marketdata.Candle;
import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import com.rapidxchange.trading.domain.marketdata.MarketStats;
import com.rapidxchange.trading.domain.marketdata.TradeTick;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * WebSocket message payload pushed to {@code /topic/market/{symbol}}: rolling 24h statistics, the
 * latest trades (newest first) and recent one-minute candles (oldest first).
 *
 * <p>Prices are converted from ticks to BigDecimal at this adapter boundary — ADR-006 — with the
 * fixed multiplier of 100. Statistics fields are {@code null} until the symbol has traded.
 */
public record MarketUpdateMessage(
    String symbol, Stats stats, List<Trade> trades, List<Bar> candles, Instant asOf) {

  /** Trades included per message; the full tape (100) is available over REST. */
  static final int MAX_TRADES = 30;

  /** Candles included per message. */
  static final int MAX_CANDLES = 60;

  public record Stats(
      BigDecimal last,
      BigDecimal open,
      BigDecimal high,
      BigDecimal low,
      BigDecimal vwap,
      BigDecimal changePercent,
      long volume,
      int tradeCount) {}

  public record Trade(
      String tradeId, BigDecimal price, BigDecimal quantity, Instant time, String direction) {}

  public record Bar(
      Instant openTime,
      BigDecimal open,
      BigDecimal high,
      BigDecimal low,
      BigDecimal close,
      long volume) {}

  private static final BigDecimal TICK_DIVISOR = BigDecimal.valueOf(100);

  public static MarketUpdateMessage from(MarketSnapshot snap) {
    List<Candle> all = snap.candles();
    List<Candle> recent = all.subList(Math.max(0, all.size() - MAX_CANDLES), all.size());
    return new MarketUpdateMessage(
        snap.symbol().value(),
        toStats(snap.stats()),
        snap.recentTrades().stream().limit(MAX_TRADES).map(MarketUpdateMessage::toTrade).toList(),
        recent.stream().map(MarketUpdateMessage::toBar).toList(),
        snap.asOf());
  }

  private static Stats toStats(MarketStats s) {
    return new Stats(
        toPrice(s.last()),
        toPrice(s.open()),
        toPrice(s.high()),
        toPrice(s.low()),
        s.vwapTicks().map(t -> t.divide(TICK_DIVISOR, 4, RoundingMode.HALF_UP)).orElse(null),
        s.changePercent().orElse(null),
        s.volumeLots(),
        s.tradeCount());
  }

  private static Trade toTrade(TradeTick t) {
    return new Trade(
        t.tradeId().toString(),
        toPrice(t.price()),
        BigDecimal.valueOf(t.quantity().lots()),
        t.occurredAt(),
        t.direction().name());
  }

  private static Bar toBar(Candle c) {
    return new Bar(
        c.openTime(),
        toPrice(c.open()),
        toPrice(c.high()),
        toPrice(c.low()),
        toPrice(c.close()),
        c.volumeLots());
  }

  private static BigDecimal toPrice(Optional<Price> price) {
    return price.map(MarketUpdateMessage::toPrice).orElse(null);
  }

  private static BigDecimal toPrice(Price p) {
    return BigDecimal.valueOf(p.ticks()).divide(TICK_DIVISOR, 2, RoundingMode.UNNECESSARY);
  }
}
