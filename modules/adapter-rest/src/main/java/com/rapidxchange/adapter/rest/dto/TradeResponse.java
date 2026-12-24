package com.rapidxchange.adapter.rest.dto;

import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import com.rapidxchange.trading.domain.marketdata.TradeTick;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

/**
 * One entry on the public trade tape.
 *
 * @param direction {@code UP}, {@code DOWN} or {@code FLAT} — the price movement versus the
 *     previous trade (tick rule). The engine does not record which side was the aggressor.
 * @param quantity traded quantity in lots
 */
public record TradeResponse(
    String tradeId, BigDecimal price, BigDecimal quantity, Instant time, String direction) {

  private static final BigDecimal TICK_DIVISOR = BigDecimal.valueOf(100);

  /** The whole tape of the snapshot, newest first. */
  public static List<TradeResponse> listFrom(MarketSnapshot snapshot) {
    return snapshot.recentTrades().stream().map(TradeResponse::from).toList();
  }

  private static TradeResponse from(TradeTick t) {
    return new TradeResponse(
        t.tradeId().toString(),
        BigDecimal.valueOf(t.price().ticks()).divide(TICK_DIVISOR, 2, RoundingMode.UNNECESSARY),
        BigDecimal.valueOf(t.quantity().lots()),
        t.occurredAt(),
        t.direction().name());
  }
}
