package com.rapidxchange.trading.domain.marketdata;

import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Symbol;
import com.rapidxchange.trading.domain.event.TradeExecuted;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Accumulates the {@link TradeExecuted} events of one instrument into market statistics, a trade
 * tape and one-minute candles.
 *
 * <p><b>Thread safety</b>: NOT thread-safe, by the same single-writer design as {@code OrderBook}
 * (ADR-003): only the matching thread mutates it. Other threads read the immutable {@link
 * MarketSnapshot} produced by {@link #snapshot()}.
 *
 * <p><b>Window</b>: statistics cover a rolling 24-hour window <em>anchored at the most recent
 * trade</em>, not at the wall clock. An idle market therefore keeps its last known high, low and
 * volume instead of silently reporting zeros. A trade that is already older than the window when it
 * arrives is ignored. At most {@value #WINDOW_MINUTES} one-minute buckets are retained regardless
 * of trade count.
 *
 * <p><b>Cost</b>: {@link #record} and {@link #snapshot()} are both cheap enough to run on the
 * matching thread. Volume, notional and trade count are maintained incrementally (added on arrival,
 * subtracted when a bucket expires). The high and low are tracked as running extremes and rescanned
 * — at most once per expired bucket — only when an expiring bucket held one of them.
 *
 * <p><b>Failure isolation</b>: arithmetic saturates rather than throwing, so market data can never
 * raise an exception into the order-matching path. Once any total saturates, the tracker falls back
 * to recomputing totals from the buckets, because subtraction is no longer exact.
 */
public final class MarketDataTracker {

  /** Length of the rolling statistics window. */
  public static final Duration WINDOW = Duration.ofHours(24);

  /** Width of one candle. */
  public static final Duration CANDLE_INTERVAL = Duration.ofMinutes(1);

  /** Trades kept for the tape. */
  public static final int MAX_RECENT_TRADES = 100;

  /** Candles included in a snapshot (the most recent ones). */
  public static final int SNAPSHOT_CANDLES = 120;

  static final int WINDOW_MINUTES = 24 * 60;
  private static final long SECONDS_PER_BUCKET = CANDLE_INTERVAL.toSeconds();

  private final Symbol symbol;

  // key = epoch minute. Natural order → firstEntry() is the oldest bucket.
  private final NavigableMap<Long, Candle> candles = new TreeMap<>();

  // newest first — addFirst() on every trade, trimmed from the tail
  private final ArrayDeque<TradeTick> recent = new ArrayDeque<>();

  // Incrementally maintained window totals
  private long windowVolume;
  private long windowNotional;
  private int windowTrades;
  private Price windowHigh;
  private Price windowLow;
  private boolean extremesStale;
  private boolean saturated;

  private Price lastPrice;
  private TradeTick.Direction lastDirection = TradeTick.Direction.FLAT;
  private long latestBucket = Long.MIN_VALUE;
  private Instant latestTradeAt;

  public MarketDataTracker(Symbol symbol) {
    this.symbol = Objects.requireNonNull(symbol, "symbol");
  }

  public Symbol symbol() {
    return symbol;
  }

  /**
   * Folds one trade into the statistics.
   *
   * @throws IllegalArgumentException if the trade belongs to a different instrument
   */
  public void record(TradeExecuted trade) {
    Objects.requireNonNull(trade, "trade");
    if (!trade.symbol().equals(symbol)) {
      throw new IllegalArgumentException(
          "Trade for " + trade.symbol() + " recorded on tracker for " + symbol);
    }

    long bucket = Math.floorDiv(trade.occurredAt().getEpochSecond(), SECONDS_PER_BUCKET);
    if (latestBucket != Long.MIN_VALUE && bucket < oldestBucketKept(latestBucket)) {
      return; // already outside the window — it would be evicted at once, and must not count
    }

    TradeTick.Direction direction = directionOf(trade.executionPrice());
    TradeTick tick =
        new TradeTick(
            trade.tradeId(),
            trade.executionPrice(),
            trade.executionQuantity(),
            trade.occurredAt(),
            direction);

    Instant bucketStart = Instant.ofEpochSecond(bucket * SECONDS_PER_BUCKET);
    Candle updated =
        candles.merge(
            bucket, Candle.first(bucketStart, tick), (existing, ignored) -> existing.with(tick));

    addToWindow(tick, updated);

    recent.addFirst(tick);
    while (recent.size() > MAX_RECENT_TRADES) {
      recent.removeLast();
    }

    lastPrice = tick.price();
    lastDirection = direction;
    if (bucket >= latestBucket) {
      latestBucket = bucket;
      latestTradeAt = trade.occurredAt();
    }
    evictExpired();
  }

  /** True once at least one trade has been recorded. */
  public boolean hasTrades() {
    return lastPrice != null;
  }

  /** Builds an immutable view of the current state. Cost is O(tape + candles shipped). */
  public MarketSnapshot snapshot() {
    return new MarketSnapshot(
        computeStats(),
        List.copyOf(recent),
        recentCandles(),
        latestTradeAt != null ? latestTradeAt : Instant.now());
  }

  // ── internals ─────────────────────────────────────────────────────────────────

  /** Tick rule: a price change sets the direction; an unchanged price keeps the previous one. */
  private TradeTick.Direction directionOf(Price price) {
    if (lastPrice == null) return TradeTick.Direction.FLAT;
    if (price.ticks() > lastPrice.ticks()) return TradeTick.Direction.UP;
    if (price.ticks() < lastPrice.ticks()) return TradeTick.Direction.DOWN;
    return lastDirection;
  }

  private static long oldestBucketKept(long newestBucket) {
    return newestBucket - WINDOW_MINUTES + 1;
  }

  private void addToWindow(TradeTick tick, Candle updatedCandle) {
    long lots = tick.quantity().lots();
    long contribution = saturatingMultiply(tick.price().ticks(), lots);
    windowVolume = saturatingAdd(windowVolume, lots);
    windowNotional = saturatingAdd(windowNotional, contribution);
    windowTrades++;

    if (windowHigh == null || tick.price().ticks() > windowHigh.ticks()) windowHigh = tick.price();
    if (windowLow == null || tick.price().ticks() < windowLow.ticks()) windowLow = tick.price();

    if (isSaturated(contribution)
        || isSaturated(windowVolume)
        || isSaturated(windowNotional)
        || isSaturated(updatedCandle.volumeLots())
        || isSaturated(updatedCandle.notionalTicks())) {
      saturated = true;
    }
  }

  private static boolean isSaturated(long v) {
    return v == Long.MAX_VALUE || v == Long.MIN_VALUE;
  }

  /** Drops buckets that fell out of the 24h window ending at the latest trade. */
  private void evictExpired() {
    long oldestKept = oldestBucketKept(latestBucket);
    Iterator<Candle> expired = candles.headMap(oldestKept, false).values().iterator();
    while (expired.hasNext()) {
      Candle gone = expired.next();
      expired.remove();
      windowVolume -= gone.volumeLots();
      windowNotional -= gone.notionalTicks();
      windowTrades -= gone.tradeCount();
      if (gone.high().equals(windowHigh) || gone.low().equals(windowLow)) {
        extremesStale = true;
      }
    }
  }

  private MarketStats computeStats() {
    if (candles.isEmpty()) return MarketStats.empty(symbol);

    long volume = windowVolume;
    long notional = windowNotional;
    int trades = windowTrades;
    if (saturated || extremesStale) {
      // Rare paths: rescan the (bounded) buckets rather than trust incremental state.
      volume = 0;
      notional = 0;
      trades = 0;
      Price high = null;
      Price low = null;
      for (Candle c : candles.values()) {
        volume = saturatingAdd(volume, c.volumeLots());
        notional = saturatingAdd(notional, c.notionalTicks());
        trades += c.tradeCount();
        if (high == null || c.high().ticks() > high.ticks()) high = c.high();
        if (low == null || c.low().ticks() < low.ticks()) low = c.low();
      }
      windowHigh = high;
      windowLow = low;
      extremesStale = false;
      if (!saturated) {
        windowVolume = volume;
        windowNotional = notional;
        windowTrades = trades;
      }
    }

    Map.Entry<Long, Candle> oldest = candles.firstEntry();
    return new MarketStats(
        symbol,
        Optional.ofNullable(lastPrice),
        Optional.of(oldest.getValue().open()),
        Optional.ofNullable(windowHigh),
        Optional.ofNullable(windowLow),
        volume,
        notional,
        trades);
  }

  /** Copies only the newest {@value #SNAPSHOT_CANDLES} buckets — O(limit), not O(window). */
  private List<Candle> recentCandles() {
    Candle[] out = new Candle[Math.min(SNAPSHOT_CANDLES, candles.size())];
    int i = out.length;
    for (Candle c : candles.descendingMap().values()) {
      if (i == 0) break;
      out[--i] = c; // fill from the back so the result is oldest-first
    }
    return List.of(out);
  }

  // ── saturating arithmetic (package-private: shared with Candle) ───────────────

  static long saturatingAdd(long a, long b) {
    long r = a + b;
    // overflow iff both operands have the same sign and the result's sign differs
    if (((a ^ r) & (b ^ r)) < 0) return a < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
    return r;
  }

  static long saturatingMultiply(long a, long b) {
    long high = Math.multiplyHigh(a, b);
    long low = a * b;
    if ((high == 0 && low >= 0) || (high == -1 && low < 0)) return low;
    return (a < 0) == (b < 0) ? Long.MAX_VALUE : Long.MIN_VALUE;
  }
}
