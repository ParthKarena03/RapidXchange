package com.rapidxchange.trading.domain.event;

import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.OrderSide;
import com.rapidxchange.trading.domain.OrderType;
import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.Symbol;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Raised when an order enters the book for the first time. Contains the full order snapshot so the
 * state can be reconstructed purely from the event log on replay.
 */
public record OrderPlaced(
    OrderId orderId,
    Symbol symbol,
    OrderSide side,
    OrderType type,
    Optional<Price> limitPrice,
    Quantity originalQuantity,
    long sequence,
    Instant placedAt,
    String idempotencyKey,
    Instant occurredAt)
    implements OrderEvent {

  public OrderPlaced {
    Objects.requireNonNull(orderId, "orderId");
    Objects.requireNonNull(symbol, "symbol");
    Objects.requireNonNull(side, "side");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(limitPrice, "limitPrice");
    Objects.requireNonNull(originalQuantity, "originalQuantity");
    Objects.requireNonNull(placedAt, "placedAt");
    Objects.requireNonNull(idempotencyKey, "idempotencyKey");
    Objects.requireNonNull(occurredAt, "occurredAt");
  }
}
