package com.rapidxchange.trading.domain.event;

import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.Symbol;
import java.time.Instant;
import java.util.Objects;

/** Raised when a resting order is removed from the book on client request. */
public record OrderCancelled(
    OrderId orderId, Symbol symbol, Quantity cancelledQuantity, Instant occurredAt)
    implements OrderEvent {

  public OrderCancelled {
    Objects.requireNonNull(orderId, "orderId");
    Objects.requireNonNull(symbol, "symbol");
    Objects.requireNonNull(cancelledQuantity, "cancelledQuantity");
    Objects.requireNonNull(occurredAt, "occurredAt");
  }
}
