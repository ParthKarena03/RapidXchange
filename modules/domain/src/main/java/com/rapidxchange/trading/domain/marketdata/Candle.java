package com.rapidxchange.trading.domain.marketdata;

import com.rapidxchange.trading.domain.Price;
import java.time.Instant;
import java.util.Objects;

/**
 * An OHLC bar covering one fixed time bucket (one minute in {@link MarketDataTracker}).
 *
 * <p>{@code notionalTicks} is the sum of {@code price × quantity} over the bucket. It is kept so
 * that volume-weighted average price can be computed exactly from candles alone, without retaining
 * every trade.
 */
public record Candle(
    Instant openTime,
    Price open,
    Price high,
    Price low,
    Price close,
    long volumeLots,
    long notionalTicks,
    int tradeCount) {

  public Candle {
    Objects.requireNonNull(openTime, "openTime");
    Objects.requireNonNull(open, "open");
    Objects.requireNonNull(high, "high");
    Objects.requireNonNull(low, "low");
    Objects.requireNonNull(close, "close");
    if (volumeLots <= 0) throw new IllegalArgumentException("volumeLots must be positive");
    if (tradeCount <= 0) throw new IllegalArgumentException("tradeCount must be positive");
    if (low.ticks() > high.ticks()) throw new IllegalArgumentException("low must be <= high");
  }

  /** Starts a bucket from its first trade. */
  static Candle first(Instant openTime, TradeTick trade) {
    long lots = trade.quantity().lots();
    return new Candle(
        openTime,
        trade.price(),
        trade.price(),
        trade.price(),
        trade.price(),
        lots,
        MarketDataTracker.saturatingMultiply(trade.price().ticks(), lots),
        1);
  }

  /** Returns this bucket updated with one more trade. */
  Candle with(TradeTick trade) {
    long lots = trade.quantity().lots();
    Price p = trade.price();
    return new Candle(
        openTime,
        open,
        p.ticks() > high.ticks() ? p : high,
        p.ticks() < low.ticks() ? p : low,
        p,
        MarketDataTracker.saturatingAdd(volumeLots, lots),
        MarketDataTracker.saturatingAdd(
            notionalTicks, MarketDataTracker.saturatingMultiply(p.ticks(), lots)),
        tradeCount + 1);
  }
}
