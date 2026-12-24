package com.rapidxchange.trading.domain.marketdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rapidxchange.trading.domain.Order;
import com.rapidxchange.trading.domain.OrderBook;
import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.Symbol;
import com.rapidxchange.trading.domain.TradeId;
import com.rapidxchange.trading.domain.event.TradeExecuted;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MarketDataTrackerTest {

  private static final Symbol PETR4 = Symbol.of("PETR4");
  // A fixed instant on an exact minute boundary keeps bucket assertions deterministic.
  private static final Instant T0 = Instant.parse("2026-03-10T12:00:00Z");

  private MarketDataTracker tracker;

  @BeforeEach
  void setUp() {
    tracker = new MarketDataTracker(PETR4);
  }

  // ── Empty state ───────────────────────────────────────────────────────────────

  @Test
  @DisplayName("a tracker with no trades reports empty statistics, not zeros")
  void should_report_empty_stats_before_any_trade() {
    var snap = tracker.snapshot();

    assertThat(tracker.hasTrades()).isFalse();
    assertThat(snap.stats().hasTrades()).isFalse();
    assertThat(snap.stats().last()).isEmpty();
    assertThat(snap.stats().vwapTicks()).isEmpty();
    assertThat(snap.stats().changePercent()).isEmpty();
    assertThat(snap.recentTrades()).isEmpty();
    assertThat(snap.candles()).isEmpty();
  }

  // ── Statistics ────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("a single trade sets last, open, high, low and volume")
  void should_populate_stats_from_a_single_trade() {
    tracker.record(trade(3050, 100, T0));

    var stats = tracker.snapshot().stats();

    assertThat(stats.last()).contains(Price.of(3050));
    assertThat(stats.open()).contains(Price.of(3050));
    assertThat(stats.high()).contains(Price.of(3050));
    assertThat(stats.low()).contains(Price.of(3050));
    assertThat(stats.volumeLots()).isEqualTo(100);
    assertThat(stats.tradeCount()).isEqualTo(1);
    assertThat(stats.changeTicks()).contains(0L);
    assertThat(stats.changePercent()).contains(new BigDecimal("0.00"));
  }

  @Test
  @DisplayName("high, low, last and open track the full sequence of trades")
  void should_track_high_low_open_and_last() {
    tracker.record(trade(3000, 100, T0));
    tracker.record(trade(3200, 100, T0.plusSeconds(10)));
    tracker.record(trade(2900, 100, T0.plusSeconds(20)));
    tracker.record(trade(3100, 100, T0.plusSeconds(30)));

    var stats = tracker.snapshot().stats();

    assertThat(stats.open()).contains(Price.of(3000));
    assertThat(stats.high()).contains(Price.of(3200));
    assertThat(stats.low()).contains(Price.of(2900));
    assertThat(stats.last()).contains(Price.of(3100));
    assertThat(stats.tradeCount()).isEqualTo(4);
  }

  @Test
  @DisplayName("VWAP weights each price by its quantity, exactly")
  void should_compute_vwap_weighted_by_quantity() {
    tracker.record(trade(3000, 100, T0)); // notional 300,000
    tracker.record(trade(3100, 300, T0.plusSeconds(5))); // notional 930,000

    var stats = tracker.snapshot().stats();

    // (300,000 + 930,000) / 400 = 3075 ticks
    assertThat(stats.volumeLots()).isEqualTo(400);
    assertThat(stats.vwapTicks()).contains(new BigDecimal("3075.0000"));
  }

  @Test
  @DisplayName("percentage change is measured from the window open and rounds half-up")
  void should_compute_percentage_change() {
    tracker.record(trade(3000, 10, T0));
    tracker.record(trade(3100, 10, T0.plusSeconds(1)));

    var stats = tracker.snapshot().stats();

    assertThat(stats.changeTicks()).contains(100L);
    assertThat(stats.changePercent()).contains(new BigDecimal("3.33"));
  }

  @Test
  @DisplayName("a falling price gives a negative change")
  void should_report_negative_change() {
    tracker.record(trade(4000, 10, T0));
    tracker.record(trade(3000, 10, T0.plusSeconds(1)));

    var stats = tracker.snapshot().stats();

    assertThat(stats.changeTicks()).contains(-1000L);
    assertThat(stats.changePercent()).contains(new BigDecimal("-25.00"));
  }

  // ── Tape ──────────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("the tape lists trades newest first")
  void should_list_tape_newest_first() {
    tracker.record(trade(3000, 1, T0));
    tracker.record(trade(3010, 2, T0.plusSeconds(1)));
    tracker.record(trade(3020, 3, T0.plusSeconds(2)));

    var tape = tracker.snapshot().recentTrades();

    assertThat(tape).extracting(t -> t.price().ticks()).containsExactly(3020L, 3010L, 3000L);
    assertThat(tape.getFirst().quantity()).isEqualTo(Quantity.of(3));
  }

  @Test
  @DisplayName("the tape is bounded so memory cannot grow with trade count")
  void should_cap_the_tape() {
    for (int i = 0; i < MarketDataTracker.MAX_RECENT_TRADES + 40; i++) {
      tracker.record(trade(3000 + i, 1, T0.plusSeconds(i)));
    }

    var tape = tracker.snapshot().recentTrades();

    assertThat(tape).hasSize(MarketDataTracker.MAX_RECENT_TRADES);
    assertThat(tape.getFirst().price().ticks())
        .isEqualTo(3000 + MarketDataTracker.MAX_RECENT_TRADES + 39);
  }

  @Test
  @DisplayName("tick rule: price change sets direction, an unchanged price keeps it")
  void should_apply_tick_rule() {
    tracker.record(trade(3000, 1, T0)); // first trade: FLAT
    tracker.record(trade(3010, 1, T0.plusSeconds(1))); // UP
    tracker.record(trade(3010, 1, T0.plusSeconds(2))); // unchanged → stays UP
    tracker.record(trade(2990, 1, T0.plusSeconds(3))); // DOWN
    tracker.record(trade(2990, 1, T0.plusSeconds(4))); // unchanged → stays DOWN

    var tape = tracker.snapshot().recentTrades(); // newest first

    assertThat(tape)
        .extracting(TradeTick::direction)
        .containsExactly(
            TradeTick.Direction.DOWN,
            TradeTick.Direction.DOWN,
            TradeTick.Direction.UP,
            TradeTick.Direction.UP,
            TradeTick.Direction.FLAT);
  }

  // ── Candles ───────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("trades in the same minute merge into one OHLC candle")
  void should_merge_same_minute_trades_into_one_candle() {
    tracker.record(trade(3000, 10, T0.plusSeconds(5)));
    tracker.record(trade(3300, 20, T0.plusSeconds(15)));
    tracker.record(trade(2800, 30, T0.plusSeconds(25)));
    tracker.record(trade(3100, 40, T0.plusSeconds(55)));

    var candles = tracker.snapshot().candles();

    assertThat(candles).hasSize(1);
    Candle c = candles.getFirst();
    assertThat(c.openTime()).isEqualTo(T0);
    assertThat(c.open().ticks()).isEqualTo(3000);
    assertThat(c.high().ticks()).isEqualTo(3300);
    assertThat(c.low().ticks()).isEqualTo(2800);
    assertThat(c.close().ticks()).isEqualTo(3100);
    assertThat(c.volumeLots()).isEqualTo(100);
    assertThat(c.tradeCount()).isEqualTo(4);
  }

  @Test
  @DisplayName("a trade on the next minute boundary opens a new candle, ordered oldest first")
  void should_open_a_new_candle_each_minute() {
    tracker.record(trade(3000, 10, T0.plusSeconds(59)));
    tracker.record(trade(3100, 10, T0.plusSeconds(60)));
    tracker.record(trade(3200, 10, T0.plusSeconds(185)));

    var candles = tracker.snapshot().candles();

    assertThat(candles)
        .extracting(Candle::openTime)
        .containsExactly(T0, T0.plusSeconds(60), T0.plusSeconds(180));
    assertThat(candles).extracting(c -> c.close().ticks()).containsExactly(3000L, 3100L, 3200L);
  }

  @Test
  @DisplayName("a snapshot carries only the most recent candles")
  void should_limit_snapshot_candles() {
    for (int i = 0; i < MarketDataTracker.SNAPSHOT_CANDLES + 30; i++) {
      tracker.record(trade(3000 + i, 1, T0.plus(Duration.ofMinutes(i))));
    }

    var candles = tracker.snapshot().candles();

    assertThat(candles).hasSize(MarketDataTracker.SNAPSHOT_CANDLES);
    assertThat(candles.getLast().close().ticks())
        .isEqualTo(3000 + MarketDataTracker.SNAPSHOT_CANDLES + 29);
    // stats still cover every candle in the window, not just the ones shipped in the snapshot
    assertThat(tracker.snapshot().stats().tradeCount())
        .isEqualTo(MarketDataTracker.SNAPSHOT_CANDLES + 30);
  }

  // ── Rolling window ────────────────────────────────────────────────────────────

  @Test
  @DisplayName("trades older than 24h before the latest trade leave the statistics")
  void should_expire_trades_outside_the_window() {
    tracker.record(trade(5000, 500, T0)); // will expire
    tracker.record(trade(3000, 100, T0.plus(Duration.ofHours(25))));

    var stats = tracker.snapshot().stats();

    assertThat(stats.tradeCount()).isEqualTo(1);
    assertThat(stats.volumeLots()).isEqualTo(100);
    assertThat(stats.high()).contains(Price.of(3000)); // 5000 is gone
    assertThat(stats.open()).contains(Price.of(3000));
  }

  @Test
  @DisplayName("trades just inside the window are kept")
  void should_keep_trades_inside_the_window() {
    tracker.record(trade(5000, 500, T0));
    tracker.record(trade(3000, 100, T0.plus(Duration.ofHours(23)).plus(Duration.ofMinutes(59))));

    var stats = tracker.snapshot().stats();

    assertThat(stats.tradeCount()).isEqualTo(2);
    assertThat(stats.high()).contains(Price.of(5000));
    assertThat(stats.open()).contains(Price.of(5000));
  }

  @Test
  @DisplayName("an idle market keeps its last known statistics")
  void should_not_decay_statistics_while_idle() {
    tracker.record(trade(3000, 100, Instant.parse("2020-01-01T00:00:00Z"))); // years ago

    assertThat(tracker.snapshot().stats().tradeCount()).isEqualTo(1);
  }

  @Test
  @DisplayName("memory is bounded to the number of buckets in the window")
  void should_bound_candle_memory() {
    // 3 days of one trade per minute
    for (int i = 0; i < 3 * 24 * 60; i++) {
      tracker.record(trade(3000, 1, T0.plus(Duration.ofMinutes(i))));
    }

    assertThat(tracker.snapshot().stats().tradeCount()).isEqualTo(MarketDataTracker.WINDOW_MINUTES);
  }

  // ── Safety ────────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("rejects a trade from a different instrument")
  void should_reject_trade_for_other_symbol() {
    var other =
        new TradeExecuted(
            TradeId.generate(),
            Symbol.of("VALE3"),
            OrderId.generate(),
            OrderId.generate(),
            Price.of(100),
            Quantity.of(1),
            T0);

    assertThatThrownBy(() -> tracker.record(other))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("VALE3");
  }

  @Test
  @DisplayName("overflowing notional saturates instead of throwing into the matching path")
  void should_saturate_instead_of_overflowing() {
    long hugePrice = Long.MAX_VALUE / 2;
    tracker.record(trade(hugePrice, 10, T0));
    tracker.record(trade(hugePrice, 10, T0.plusSeconds(1)));

    var stats = tracker.snapshot().stats();

    assertThat(stats.notionalTicks()).isEqualTo(Long.MAX_VALUE);
    assertThat(stats.volumeLots()).isEqualTo(20);
  }

  @Test
  @DisplayName("saturating helpers clamp in both directions")
  void should_saturate_in_both_directions() {
    assertThat(MarketDataTracker.saturatingAdd(Long.MAX_VALUE, 1)).isEqualTo(Long.MAX_VALUE);
    assertThat(MarketDataTracker.saturatingAdd(Long.MIN_VALUE, -1)).isEqualTo(Long.MIN_VALUE);
    assertThat(MarketDataTracker.saturatingAdd(2, 3)).isEqualTo(5);
    assertThat(MarketDataTracker.saturatingMultiply(Long.MAX_VALUE, 2)).isEqualTo(Long.MAX_VALUE);
    assertThat(MarketDataTracker.saturatingMultiply(Long.MAX_VALUE, -2)).isEqualTo(Long.MIN_VALUE);
    assertThat(MarketDataTracker.saturatingMultiply(-7, 6)).isEqualTo(-42);
    assertThat(MarketDataTracker.saturatingMultiply(7, 6)).isEqualTo(42);
  }

  @Test
  @DisplayName("snapshots are immutable and unaffected by later trades")
  void should_produce_immutable_snapshots() {
    tracker.record(trade(3000, 10, T0));
    var before = tracker.snapshot();

    tracker.record(trade(3100, 10, T0.plusSeconds(1)));

    assertThat(before.stats().tradeCount()).isEqualTo(1);
    assertThat(before.recentTrades()).hasSize(1);
    assertThatThrownBy(() -> before.recentTrades().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> before.candles().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  // ── Against the real matcher ──────────────────────────────────────────────────

  @Test
  @DisplayName("statistics agree with the trades a real OrderBook actually produces")
  void should_match_the_real_order_book() {
    OrderBook book = OrderBook.forSymbol(PETR4);

    // Two resting asks, then one buy that sweeps both and part of a third level.
    book.place(limitSell(book, 3050, 100));
    book.place(limitSell(book, 3060, 200));
    book.place(limitSell(book, 3070, 500));
    var events = book.place(limitBuy(book, 3070, 450));

    events.stream()
        .filter(TradeExecuted.class::isInstance)
        .map(TradeExecuted.class::cast)
        .forEach(tracker::record);

    var stats = tracker.snapshot().stats();

    // Fills: 100 @ 3050, 200 @ 3060, 150 @ 3070 → 450 lots
    assertThat(stats.tradeCount()).isEqualTo(3);
    assertThat(stats.volumeLots()).isEqualTo(450);
    assertThat(stats.open()).contains(Price.of(3050));
    assertThat(stats.last()).contains(Price.of(3070));
    assertThat(stats.high()).contains(Price.of(3070));
    assertThat(stats.low()).contains(Price.of(3050));
    // (100*3050 + 200*3060 + 150*3070) / 450 = 1,377,500 / 450 = 3061.1111
    assertThat(stats.vwapTicks()).contains(new BigDecimal("3061.1111"));
  }

  // ── helpers ───────────────────────────────────────────────────────────────────

  private static TradeExecuted trade(long priceTicks, long lots, Instant at) {
    return new TradeExecuted(
        TradeId.generate(),
        PETR4,
        OrderId.generate(),
        OrderId.generate(),
        Price.of(priceTicks),
        Quantity.of(lots),
        at);
  }

  private static Order limitSell(OrderBook book, long price, long qty) {
    return Order.limitSell(
        OrderId.generate(),
        PETR4,
        Price.of(price),
        Quantity.of(qty),
        book.nextSequence(),
        Instant.now(),
        "k-" + System.nanoTime());
  }

  private static Order limitBuy(OrderBook book, long price, long qty) {
    return Order.limitBuy(
        OrderId.generate(),
        PETR4,
        Price.of(price),
        Quantity.of(qty),
        book.nextSequence(),
        Instant.now(),
        "k-" + System.nanoTime());
  }
}
