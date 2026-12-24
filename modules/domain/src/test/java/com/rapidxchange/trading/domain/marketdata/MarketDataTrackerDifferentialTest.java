package com.rapidxchange.trading.domain.marketdata;

import static org.assertj.core.api.Assertions.assertThat;

import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.Symbol;
import com.rapidxchange.trading.domain.TradeId;
import com.rapidxchange.trading.domain.event.TradeExecuted;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Differential test: the tracker maintains its window totals incrementally (add on arrival,
 * subtract on expiry, lazy rescan for high/low). That is exactly the kind of optimisation that is
 * easy to get subtly wrong, so this test replays thousands of random trades — including late,
 * out-of-order and out-of-window ones — and compares every statistic against a naive brute-force
 * recomputation after <em>every single trade</em>.
 */
class MarketDataTrackerDifferentialTest {

  private static final Symbol SYM = Symbol.of("PETR4");
  private static final long WINDOW_MIN = MarketDataTracker.WINDOW_MINUTES;

  /** One accepted trade in arrival order, for the brute-force oracle. */
  private record Seen(long bucket, long price, long lots) {}

  @Test
  @DisplayName("incremental statistics equal brute-force recomputation after every trade")
  void should_match_brute_force_for_random_trade_streams() {
    for (long seed = 1; seed <= 12; seed++) {
      runStream(seed, 2_500);
    }
  }

  private void runStream(long seed, int trades) {
    Random rnd = new Random(seed);
    var tracker = new MarketDataTracker(SYM);
    List<Seen> accepted = new ArrayList<>();
    long clockMinute = 29_000_000L; // arbitrary epoch minute
    long latest = Long.MIN_VALUE;

    for (int i = 0; i < trades; i++) {
      long minute;
      int dice = rnd.nextInt(100);
      if (dice < 70) {
        clockMinute += rnd.nextInt(3); // mostly the same or next minutes
        minute = clockMinute;
      } else if (dice < 80) {
        clockMinute += rnd.nextInt(60 * 8); // jump of up to 8h — drives bucket expiry
        minute = clockMinute;
      } else if (dice < 95) {
        minute = clockMinute - rnd.nextInt(30); // slightly late, still in window
      } else {
        minute = clockMinute - WINDOW_MIN - rnd.nextInt(500); // far too old
      }
      long price = 1 + rnd.nextInt(40) * 5; // few distinct prices → many ties at the extremes
      long lots = 1 + rnd.nextInt(500);
      long second = minute * 60 + rnd.nextInt(60);

      tracker.record(trade(price, lots, Instant.ofEpochSecond(second)));

      // oracle ---------------------------------------------------------------
      long bucket = Math.floorDiv(second, 60);
      if (latest == Long.MIN_VALUE || bucket >= latest - WINDOW_MIN + 1) {
        accepted.add(new Seen(bucket, price, lots));
        latest = Math.max(latest, bucket);
      }
      assertMatches(tracker, accepted, latest, "seed=" + seed + " trade#" + i);
    }
  }

  private static void assertMatches(
      MarketDataTracker tracker, List<Seen> accepted, long latest, String ctx) {
    long oldestKept = latest - WINDOW_MIN + 1;
    long volume = 0;
    long notional = 0;
    int count = 0;
    long high = Long.MIN_VALUE;
    long low = Long.MAX_VALUE;
    long openBucket = Long.MAX_VALUE;
    long open = -1;
    for (Seen s : accepted) {
      if (s.bucket() < oldestKept) continue;
      volume += s.lots();
      notional += s.price() * s.lots();
      count++;
      high = Math.max(high, s.price());
      low = Math.min(low, s.price());
      if (s.bucket() < openBucket) { // earliest bucket; first arrival within it wins
        openBucket = s.bucket();
        open = s.price();
      }
    }
    long last = accepted.get(accepted.size() - 1).price();

    var stats = tracker.snapshot().stats();
    assertThat(stats.tradeCount()).as(ctx + " count").isEqualTo(count);
    assertThat(stats.volumeLots()).as(ctx + " volume").isEqualTo(volume);
    assertThat(stats.notionalTicks()).as(ctx + " notional").isEqualTo(notional);
    assertThat(stats.high().orElseThrow().ticks()).as(ctx + " high").isEqualTo(high);
    assertThat(stats.low().orElseThrow().ticks()).as(ctx + " low").isEqualTo(low);
    assertThat(stats.open().orElseThrow().ticks()).as(ctx + " open").isEqualTo(open);
    assertThat(stats.last().orElseThrow().ticks()).as(ctx + " last").isEqualTo(last);
  }

  @Test
  @DisplayName("a trade already older than the window is ignored entirely")
  void should_ignore_trades_older_than_the_window() {
    var tracker = new MarketDataTracker(SYM);
    Instant now = Instant.parse("2026-03-10T12:00:00Z");
    tracker.record(trade(3000, 10, now));

    tracker.record(trade(9999, 999, now.minusSeconds(26 * 3600)));

    var snap = tracker.snapshot();
    assertThat(snap.stats().tradeCount()).isEqualTo(1);
    assertThat(snap.stats().high().orElseThrow().ticks()).isEqualTo(3000);
    assertThat(snap.recentTrades()).hasSize(1);
    assertThat(snap.stats().last().orElseThrow().ticks()).isEqualTo(3000);
  }

  @Test
  @DisplayName("a slightly late trade lands in its own earlier bucket")
  void should_place_a_late_trade_in_its_own_bucket() {
    var tracker = new MarketDataTracker(SYM);
    Instant now = Instant.parse("2026-03-10T12:30:00Z");
    tracker.record(trade(3000, 10, now));
    tracker.record(trade(3100, 20, now.minusSeconds(10 * 60)));

    var candles = tracker.snapshot().candles();

    assertThat(candles).hasSize(2);
    assertThat(candles.getFirst().open().ticks()).isEqualTo(3100); // the late one sorts first
    assertThat(candles.getLast().close().ticks()).isEqualTo(3000);
  }

  @Test
  @DisplayName("once totals saturate, statistics stay consistent as buckets expire")
  void should_stay_consistent_after_saturation_and_expiry() {
    var tracker = new MarketDataTracker(SYM);
    Instant t0 = Instant.parse("2026-03-10T00:00:00Z");
    long huge = Long.MAX_VALUE / 2;
    tracker.record(trade(huge, 10, t0)); // saturates notional
    tracker.record(trade(3000, 5, t0.plusSeconds(3600)));
    tracker.record(trade(3100, 7, t0.plusSeconds(26 * 3600))); // expires both earlier buckets

    var stats = tracker.snapshot().stats();

    assertThat(stats.tradeCount()).isEqualTo(1);
    assertThat(stats.volumeLots()).isEqualTo(7);
    assertThat(stats.notionalTicks()).isEqualTo(3100L * 7);
    assertThat(stats.high().orElseThrow().ticks()).isEqualTo(3100);
  }

  private static TradeExecuted trade(long price, long lots, Instant at) {
    return new TradeExecuted(
        TradeId.generate(),
        SYM,
        OrderId.generate(),
        OrderId.generate(),
        Price.of(price),
        Quantity.of(lots),
        at);
  }
}
