package com.rapidxchange.adapter.rest.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rapidxchange.adapter.rest.handler.GlobalExceptionHandler;
import com.rapidxchange.trading.application.port.inbound.GetMarketDataUseCase;
import com.rapidxchange.trading.domain.OrderId;
import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.Quantity;
import com.rapidxchange.trading.domain.Symbol;
import com.rapidxchange.trading.domain.TradeId;
import com.rapidxchange.trading.domain.event.TradeExecuted;
import com.rapidxchange.trading.domain.marketdata.MarketDataTracker;
import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MarketDataController.class)
@Import(GlobalExceptionHandler.class)
class MarketDataControllerTest {

  @Autowired private MockMvc mvc;

  @MockBean private GetMarketDataUseCase getMarketDataUseCase;

  @Test
  void should_return_200_with_statistics() throws Exception {
    when(getMarketDataUseCase.getMarketData("PETR4")).thenReturn(Optional.of(snapshot()));

    mvc.perform(get("/api/v1/markets/PETR4/stats"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.symbol").value("PETR4"))
        .andExpect(jsonPath("$.lastPrice").value(31.0))
        .andExpect(jsonPath("$.highPrice").value(32.0))
        .andExpect(jsonPath("$.volume").value(300))
        .andExpect(jsonPath("$.tradeCount").value(3));
  }

  @Test
  void should_return_200_with_empty_statistics_for_untraded_symbol() throws Exception {
    when(getMarketDataUseCase.getMarketData("VALE3")).thenReturn(Optional.empty());

    mvc.perform(get("/api/v1/markets/VALE3/stats"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.symbol").value("VALE3"))
        .andExpect(jsonPath("$.lastPrice").doesNotExist())
        .andExpect(jsonPath("$.tradeCount").value(0));
  }

  @Test
  void should_return_tape_newest_first() throws Exception {
    when(getMarketDataUseCase.getMarketData("PETR4")).thenReturn(Optional.of(snapshot()));

    mvc.perform(get("/api/v1/markets/PETR4/trades?limit=1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].price").value(31.0))
        .andExpect(jsonPath("$[0].direction").value("DOWN")); // 31.00 after 32.00
  }

  @Test
  void should_return_candles() throws Exception {
    when(getMarketDataUseCase.getMarketData("PETR4")).thenReturn(Optional.of(snapshot()));

    mvc.perform(get("/api/v1/markets/PETR4/candles"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].open").value(30.0))
        .andExpect(jsonPath("$[0].close").value(31.0));
  }

  @Test
  void should_return_400_when_limit_is_not_a_number() throws Exception {
    mvc.perform(get("/api/v1/markets/PETR4/trades?limit=abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));
  }

  private static MarketSnapshot snapshot() {
    var tracker = new MarketDataTracker(Symbol.of("PETR4"));
    tracker.record(trade(3000, Instant.parse("2026-03-10T12:00:05Z")));
    tracker.record(trade(3200, Instant.parse("2026-03-10T12:00:20Z")));
    tracker.record(trade(3100, Instant.parse("2026-03-10T12:00:40Z")));
    return tracker.snapshot();
  }

  private static TradeExecuted trade(long ticks, Instant at) {
    return new TradeExecuted(
        TradeId.generate(),
        Symbol.of("PETR4"),
        OrderId.generate(),
        OrderId.generate(),
        Price.of(ticks),
        Quantity.of(100),
        at);
  }
}
