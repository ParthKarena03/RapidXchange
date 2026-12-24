package com.rapidxchange.trading.domain.marketdata;

import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.TradeId;
import java.time.Instant;
import java.util.Objects;

/**
 * One executed trade as it appears on the public trade tape.
 *
 * <p>The matching engine does not record which side was the aggressor, so the tape reports the
 * {@link Direction} of the price relative to the previous trade instead (the classic "tick rule").
 */
public record TradeTick(
    TradeId tradeId, Price price, Quantity quantity, Instant occurredAt, Direction direction) {

  /** Price movement versus the previous trade. */
  public enum Direction {
    UP,
    DOWN,
    FLAT
  }

  public TradeTick {
    Objects.requireNonNull(tradeId, "tradeId");
    Objects.requireNonNull(price, "price");
    Objects.requireNonNull(quantity, "quantity");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(direction, "direction");
  }
}
