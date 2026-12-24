package com.rapidxchange.adapter.rest.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.rapidxchange.adapter.rest.dto.CandleResponse;
import com.rapidxchange.adapter.rest.dto.MarketStatsResponse;
import com.rapidxchange.adapter.rest.dto.TradeResponse;
import com.rapidxchange.trading.application.port.inbound.GetMarketDataUseCase;
import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.Symbol;
import com.rapidxchange.trading.domain.TradeId;
import com.rapidxchange.trading.domain.event.TradeExecuted;
import com.rapidxchange.trading.domain.marketdata.MarketDataTracker;
import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Controller and DTO behaviour without a Spring context: tick → decimal conversion, empty-market
 * answers and limit handling.
 */
class MarketDataControllerLogicTest {

  private static final Instant T0 = Instant.parse("2026-03-10T12:00:00Z");

  /** Serves one prepared snapshot for PETR4, nothing for any other symbol. */
  private final GetMarketDataUseCase useCase =
      new GetMarketDataUseCase() {
        private final MarketSnapshot petr4 = petr4Snapshot();

        @Override
        public Optional<MarketSnapshot> getMarketData(String symbol) {
          return "PETR4".equalsIgnoreCase(symbol) ? Optional.of(petr4) : Optional.empty();
        }

        @Override
        public Map<String, MarketSnapshot> getAllMarketData() {
          return Map.of("PETR4", petr4);
        }
      };

  private final MarketDataController controller = new MarketDataController(useCase);

  // ── stats ─────────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("stats convert ticks to decimal prices at the boundary")
  void should_convert_stats_to_decimals() {
    MarketStatsResponse stats = controller.getStats("PETR4").getBody();

    assertThat(stats.symbol()).isEqualTo("PETR4");
    assertThat(stats.lastPrice()).isEqualByComparingTo("31.00");
    assertThat(stats.openPrice()).isEqualByComparingTo("30.00");
    assertThat(stats.highPrice()).isEqualByComparingTo("32.00");
    assertThat(stats.lowPrice()).isEqualByComparingTo("29.00");
    assertThat(stats.volume()).isEqualTo(400);
    assertThat(stats.tradeCount()).isEqualTo(4);
    assertThat(stats.change()).isEqualByComparingTo("1.00");
    assertThat(stats.changePercent()).isEqualByComparingTo("3.33");
    // notional = 100*3000 + 100*3200 + 100*2900 + 100*3100 = 1,220,000 ticks → /400 = 3050 ticks
    assertThat(stats.vwap()).isEqualByComparingTo(new BigDecimal("30.5000"));
  }

  @Test
  @DisplayName("stats are matched case-insensitively and reported under the canonical symbol")
  void should_accept_lowercase_symbol() {
    assertThat(controller.getStats("petr4").getBody().tradeCount()).isEqualTo(4);
  }

  @Test
  @DisplayName("a symbol that never traded is an empty market, not an error")
  void should_return_empty_stats_for_untraded_symbol() {
    var response = controller.getStats("vale3");

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    MarketStatsResponse stats = response.getBody();
    assertThat(stats.symbol()).isEqualTo("VALE3");
    assertThat(stats.lastPrice()).isNull();
    assertThat(stats.vwap()).isNull();
    assertThat(stats.changePercent()).isNull();
    assertThat(stats.volume()).isZero();
    assertThat(stats.tradeCount()).isZero();
  }

  // ── trades ────────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("the tape is returned newest first with decimal prices and directions")
  void should_return_tape_newest_first() {
    var trades = controller.getTrades("PETR4", 50).getBody();

    assertThat(trades).hasSize(4);
    assertThat(trades)
        .extracting(t -> t.price().toPlainString())
        .containsExactly("31.00", "29.00", "32.00", "30.00");
    assertThat(trades)
        .extracting(TradeResponse::direction)
        .containsExactly("UP", "DOWN", "UP", "FLAT");
    assertThat(trades.getFirst().quantity()).isEqualByComparingTo("100");
  }

  @Test
  @DisplayName("the trade limit trims the tape and is clamped into 1..100")
  void should_apply_and_clamp_trade_limit() {
    assertThat(controller.getTrades("PETR4", 2).getBody()).hasSize(2);
    assertThat(controller.getTrades("PETR4", 0).getBody()).hasSize(1);
    assertThat(controller.getTrades("PETR4", -5).getBody()).hasSize(1);
    assertThat(controller.getTrades("PETR4", 100_000).getBody()).hasSize(4);
  }

  @Test
  @DisplayName("an untraded symbol has an empty tape")
  void should_return_empty_tape_for_untraded_symbol() {
    assertThat(controller.getTrades("VALE3", 50).getBody()).isEmpty();
  }

  // ── candles ───────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("candles are returned oldest first and the limit keeps the most recent")
  void should_return_most_recent_candles_oldest_first() {
    var all = controller.getCandles("PETR4", 60).getBody();
    assertThat(all).hasSize(2);
    assertThat(all.getFirst().openTime()).isEqualTo(T0);
    assertThat(all.getFirst().open()).isEqualByComparingTo("30.00");
    assertThat(all.getFirst().high()).isEqualByComparingTo("32.00");
    assertThat(all.getFirst().low()).isEqualByComparingTo("30.00");
    assertThat(all.getFirst().close()).isEqualByComparingTo("32.00");
    assertThat(all.getFirst().volume()).isEqualTo(200);

    var latest = controller.getCandles("PETR4", 1).getBody();
    assertThat(latest).hasSize(1);
    assertThat(latest.getFirst().openTime()).isEqualTo(T0.plusSeconds(60));
  }

  @Test
  @DisplayName("an untraded symbol has no candles")
  void should_return_no_candles_for_untraded_symbol() {
    assertThat(controller.getCandles("VALE3", 60).getBody()).isEmpty();
  }

  @Test
  @DisplayName("DTO mapping is exact: no rounding of whole-tick prices")
  void should_map_candle_dto_exactly() {
    CandleResponse c = CandleResponse.listFrom(petr4Snapshot()).getLast();
    assertThat(c.open()).isEqualByComparingTo("29.00");
    assertThat(c.close()).isEqualByComparingTo("31.00");
  }

  // ── fixture ───────────────────────────────────────────────────────────────────

  /** Minute 1: 30.00, 32.00. Minute 2: 29.00, 31.00. Each 100 lots. */
  private static MarketSnapshot petr4Snapshot() {
    var tracker = new MarketDataTracker(Symbol.of("PETR4"));
    tracker.record(trade(3000, T0.plusSeconds(5)));
    tracker.record(trade(3200, T0.plusSeconds(30)));
    tracker.record(trade(2900, T0.plusSeconds(65)));
    tracker.record(trade(3100, T0.plusSeconds(90)));
    return tracker.snapshot();
  }

  private static TradeExecuted trade(long priceTicks, Instant at) {
    return new TradeExecuted(
        TradeId.generate(),
        Symbol.of("PETR4"),
        OrderId.generate(),
        OrderId.generate(),
        Price.of(priceTicks),
        Quantity.of(100),
        at);
  }
}
