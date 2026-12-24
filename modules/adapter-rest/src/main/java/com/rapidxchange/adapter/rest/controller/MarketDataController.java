package com.rapidxchange.adapter.rest.controller;

import com.rapidxchange.adapter.rest.dto.CandleResponse;
import com.rapidxchange.adapter.rest.dto.MarketStatsResponse;
import com.rapidxchange.adapter.rest.dto.TradeResponse;
import com.rapidxchange.trading.application.port.inbound.GetMarketDataUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter for trade-derived market data: rolling 24h statistics, the trade tape and one-minute
 * candles. Query side of CQRS, like {@link OrderBookController}.
 *
 * <p>A symbol that has not traded yet is a valid, empty market: statistics come back with {@code
 * null} prices and a zero trade count, and the tape and candle lists are empty — never a 404.
 * Out-of-range {@code limit} values are clamped to the documented bounds rather than rejected.
 */
@RestController
@RequestMapping("/api/v1/markets")
@Tag(name = "Market Data", description = "Trade statistics, trade tape and candles")
public class MarketDataController {

  static final int MAX_TRADES = 100;
  static final int MAX_CANDLES = 120;

  private final GetMarketDataUseCase getMarketDataUseCase;

  public MarketDataController(GetMarketDataUseCase getMarketDataUseCase) {
    this.getMarketDataUseCase = getMarketDataUseCase;
  }

  @GetMapping("/{symbol}/stats")
  @Operation(
      summary = "Get rolling 24h statistics: last, open, high, low, VWAP, change, volume",
      responses = {
        @ApiResponse(responseCode = "200", description = "Statistics (empty if never traded)")
      })
  public ResponseEntity<MarketStatsResponse> getStats(@PathVariable String symbol) {
    var response =
        getMarketDataUseCase
            .getMarketData(symbol)
            .map(MarketStatsResponse::from)
            .orElseGet(() -> MarketStatsResponse.empty(symbol.toUpperCase()));
    return ResponseEntity.ok(response);
  }

  @GetMapping("/{symbol}/trades")
  @Operation(
      summary = "Get the trade tape, newest first",
      responses = {@ApiResponse(responseCode = "200", description = "Trades (may be empty)")})
  public ResponseEntity<List<TradeResponse>> getTrades(
      @PathVariable String symbol,
      @Parameter(description = "Number of trades to return, 1–100 (default 50)")
          @RequestParam(defaultValue = "50")
          int limit) {
    int n = clamp(limit, MAX_TRADES);
    List<TradeResponse> trades =
        getMarketDataUseCase.getMarketData(symbol).map(TradeResponse::listFrom).orElseGet(List::of);
    return ResponseEntity.ok(trades.stream().limit(n).toList());
  }

  @GetMapping("/{symbol}/candles")
  @Operation(
      summary = "Get one-minute OHLC candles, oldest first",
      responses = {@ApiResponse(responseCode = "200", description = "Candles (may be empty)")})
  public ResponseEntity<List<CandleResponse>> getCandles(
      @PathVariable String symbol,
      @Parameter(description = "Number of most recent candles to return, 1–120 (default 60)")
          @RequestParam(defaultValue = "60")
          int limit) {
    int n = clamp(limit, MAX_CANDLES);
    List<CandleResponse> candles =
        getMarketDataUseCase
            .getMarketData(symbol)
            .map(CandleResponse::listFrom)
            .orElseGet(List::of);
    int from = Math.max(0, candles.size() - n);
    return ResponseEntity.ok(candles.subList(from, candles.size()));
  }

  private static int clamp(int requested, int max) {
    return Math.max(1, Math.min(requested, max));
  }
}
