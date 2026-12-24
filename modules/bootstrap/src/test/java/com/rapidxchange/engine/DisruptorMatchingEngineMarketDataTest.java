package com.rapidxchange.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.rapidxchange.infra.InMemoryIdempotencyStore;
import com.rapidxchange.trading.application.command.CancelOrderCommand;
import com.rapidxchange.trading.application.command.PlaceOrderCommand;
import com.rapidxchange.trading.application.port.outbound.DomainEventPublisher;
import com.rapidxchange.trading.application.port.outbound.OrderEventStore;
import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.OrderSide;
import com.rapidxchange.trading.domain.OrderType;
import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.event.OrderEvent;
import com.rapidxchange.trading.domain.event.TradeExecuted;
import com.rapidxchange.trading.domain.marketdata.TradeTick;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Market data as seen through the real engine: statistics, tape and candles derived from the trades
 * the matching thread actually produces — and rebuilt from the event log after a restart.
 */
class DisruptorMatchingEngineMarketDataTest {

  private final List<OrderEvent> log = new CopyOnWriteArrayList<>();

  @Test
  @DisplayName("a symbol with resting orders but no trade has no market data yet")
  void should_have_no_market_data_before_the_first_trade() {
    var engine = engine();
    try {
      engine.place(order("PETR4", OrderSide.BUY, 3050, 100));

      assertThat(engine.getMarketData("PETR4")).isEmpty();
      assertThat(engine.getAllMarketData()).isEmpty();
    } finally {
      engine.stop();
    }
  }

  @Test
  @DisplayName("market data includes a trade by the time the placing call returns")
  void should_expose_the_trade_as_soon_as_place_returns() {
    var engine = engine();
    try {
      engine.place(order("PETR4", OrderSide.SELL, 3050, 100));
      engine.place(order("PETR4", OrderSide.BUY, 3050, 40)); // trades 40 @ 3050

      // No waiting: the snapshot is published before the placer is acknowledged.
      var stats = engine.getMarketData("PETR4").orElseThrow().stats();

      assertThat(stats.tradeCount()).isEqualTo(1);
      assertThat(stats.volumeLots()).isEqualTo(40);
      assertThat(stats.last()).contains(Price.of(3050));
    } finally {
      engine.stop();
    }
  }

  @Test
  @DisplayName("each symbol keeps its own statistics")
  void should_keep_symbols_separate() {
    var engine = engine();
    try {
      trade(engine, "PETR4", 3050, 100);
      trade(engine, "VALE3", 6820, 25);
      trade(engine, "VALE3", 6830, 25);

      assertThat(engine.getMarketData("PETR4").orElseThrow().stats().tradeCount()).isEqualTo(1);
      assertThat(engine.getMarketData("VALE3").orElseThrow().stats().tradeCount()).isEqualTo(2);
      assertThat(engine.getAllMarketData()).containsOnlyKeys("PETR4", "VALE3");
    } finally {
      engine.stop();
    }
  }

  @Test
  @DisplayName("a sweep across price levels produces one tape entry per fill")
  void should_record_every_fill_of_a_sweep() {
    var engine = engine();
    try {
      engine.place(order("PETR4", OrderSide.SELL, 3050, 100));
      engine.place(order("PETR4", OrderSide.SELL, 3060, 100));
      engine.place(order("PETR4", OrderSide.BUY, 3060, 150));

      var snap = engine.getMarketData("PETR4").orElseThrow();

      assertThat(snap.stats().tradeCount()).isEqualTo(2);
      assertThat(snap.stats().volumeLots()).isEqualTo(150);
      assertThat(snap.recentTrades())
          .extracting(t -> t.price().ticks())
          .containsExactly(3060L, 3050L);
      assertThat(snap.recentTrades().getFirst().direction()).isEqualTo(TradeTick.Direction.UP);
    } finally {
      engine.stop();
    }
  }

  @Test
  @DisplayName("cancelling an order does not change market data")
  void should_ignore_cancels() {
    var engine = engine();
    try {
      trade(engine, "PETR4", 3050, 100);
      var before = engine.getMarketData("PETR4").orElseThrow();
      String resting = engine.place(order("PETR4", OrderSide.BUY, 3000, 10));

      engine.cancel(new CancelOrderCommand(key(), resting));

      assertThat(engine.getMarketData("PETR4").orElseThrow().stats()).isEqualTo(before.stats());
    } finally {
      engine.stop();
    }
  }

  @Test
  @DisplayName("after a restart, market data is rebuilt from the log with the original trades")
  void should_rebuild_market_data_after_restart() {
    var first = engine();
    com.rapidxchange.trading.domain.marketdata.MarketSnapshot before;
    try {
      first.place(order("PETR4", OrderSide.SELL, 3050, 100));
      first.place(order("PETR4", OrderSide.BUY, 3050, 30));
      first.place(order("PETR4", OrderSide.SELL, 3080, 50));
      first.place(order("PETR4", OrderSide.BUY, 3080, 50));
      before = first.getMarketData("PETR4").orElseThrow();
    } finally {
      first.stop();
    }

    var restarted = engine();
    try {
      var after = restarted.getMarketData("PETR4").orElseThrow();

      assertThat(after.stats()).isEqualTo(before.stats());
      // The very same trades — ids and timestamps — not re-derived look-alikes stamped "now".
      assertThat(after.recentTrades()).isEqualTo(before.recentTrades());
      assertThat(after.asOf()).isEqualTo(before.asOf());
    } finally {
      restarted.stop();
    }
  }

  @Test
  @DisplayName("market data keeps accumulating after a restart")
  void should_continue_accumulating_after_restart() {
    var first = engine();
    try {
      trade(first, "PETR4", 3050, 100);
    } finally {
      first.stop();
    }

    var restarted = engine();
    try {
      trade(restarted, "PETR4", 3070, 50);

      var stats = restarted.getMarketData("PETR4").orElseThrow().stats();

      assertThat(stats.tradeCount()).isEqualTo(2);
      assertThat(stats.volumeLots()).isEqualTo(150);
      assertThat(stats.open()).contains(Price.of(3050));
      assertThat(stats.last()).contains(Price.of(3070));
    } finally {
      restarted.stop();
    }
  }

  @Test
  @DisplayName("the trades in the log are the trades on the tape")
  void should_match_the_event_log() {
    var engine = engine();
    try {
      trade(engine, "PETR4", 3050, 100);
      trade(engine, "PETR4", 3055, 20);

      var logged =
          log.stream()
              .filter(TradeExecuted.class::isInstance)
              .map(e -> ((TradeExecuted) e).tradeId())
              .toList();
      var onTape =
          engine.getMarketData("PETR4").orElseThrow().recentTrades().stream()
              .map(TradeTick::tradeId)
              .toList();

      assertThat(onTape).containsExactlyInAnyOrderElementsOf(logged);
    } finally {
      engine.stop();
    }
  }

  // ── harness ───────────────────────────────────────────────────────────────────

  /** Rests a sell and crosses it with a buy, producing exactly one trade. */
  private static void trade(DisruptorMatchingEngine engine, String symbol, long price, long lots) {
    engine.place(order(symbol, OrderSide.SELL, price, lots));
    engine.place(order(symbol, OrderSide.BUY, price, lots));
  }

  /** A fresh engine over the shared, accumulating event log — i.e. a restart. */
  private DisruptorMatchingEngine engine() {
    OrderEventStore store =
        new OrderEventStore() {
          @Override
          public void append(long engineSequence, List<OrderEvent> events) {
            log.addAll(events);
          }

          @Override
          public List<OrderEvent> loadEvents(OrderId orderId) {
            return List.of();
          }

          @Override
          public long lastEngineSequence() {
            return 0L;
          }

          @Override
          public List<OrderEvent> loadAll() {
            return new ArrayList<>(log);
          }
        };

    var registry = new SimpleMeterRegistry();
    var engine =
        new DisruptorMatchingEngine(
            store,
            (DomainEventPublisher) events -> {},
            new InMemoryIdempotencyStore(),
            new MatchingMetrics(registry),
            registry,
            ObservationRegistry.create());

    ReflectionTestUtils.setField(engine, "ringBufferSize", 1024);
    ReflectionTestUtils.setField(engine, "commandTimeoutMs", 5_000L);
    engine.start();
    return engine;
  }

  private static PlaceOrderCommand order(
      String symbol, OrderSide side, long priceTicks, long lots) {
    return new PlaceOrderCommand(
        key(), symbol, side, OrderType.LIMIT, priceTicks, lots, Instant.now());
  }

  private static String key() {
    return UUID.randomUUID().toString();
  }
}
