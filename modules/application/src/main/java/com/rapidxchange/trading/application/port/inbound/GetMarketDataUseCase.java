package com.rapidxchange.trading.application.port.inbound;

import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import java.util.Map;
import java.util.Optional;

/**
 * Primary port: read trade-derived market data (statistics, trade tape, candles). Part of the query
 * side of CQRS, alongside {@link GetBookSnapshotUseCase}.
 *
 * <p>Statistics are derived from executed trades only, so they are available for a symbol after its
 * first trade — a symbol with resting orders but no trades has an order book but no market data
 * yet.
 */
public interface GetMarketDataUseCase {

  /**
   * Returns the current market data for the symbol.
   *
   * @return {@link Optional#empty()} when the symbol has not traded yet; callers should treat this
   *     as "no statistics", not as an error.
   */
  Optional<MarketSnapshot> getMarketData(String symbol);

  /**
   * Returns market data for every symbol that has traded. Used by streaming adapters to push
   * updates without knowing which symbols are active.
   *
   * @return unmodifiable map of symbol → snapshot; empty if nothing has traded yet.
   */
  Map<String, MarketSnapshot> getAllMarketData();
}
