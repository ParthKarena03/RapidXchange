package com.rapidxchange.adapter.ws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rapidxchange.adapter.ws.dto.MarketUpdateMessage;
import com.rapidxchange.adapter.ws.streaming.MarketDataStreamingService;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessageSendingOperations;

@ExtendWith(MockitoExtension.class)
class MarketDataStreamingServiceTest {

  @Mock private GetMarketDataUseCase marketDataUseCase;
  @Mock private SimpMessageSendingOperations messagingTemplate;
  @InjectMocks private MarketDataStreamingService streamingService;

  @Test
  void should_not_push_when_nothing_has_traded() {
    when(marketDataUseCase.getAllMarketData()).thenReturn(Map.of());

    streamingService.pushMarketUpdates();

    verify(messagingTemplate, never()).convertAndSend(any(String.class), any(Object.class));
  }

  @Test
  void should_push_each_symbol_to_its_own_topic() {
    when(marketDataUseCase.getAllMarketData())
        .thenReturn(Map.of("PETR4", snapshot("PETR4", 3050), "VALE3", snapshot("VALE3", 6820)));

    streamingService.pushMarketUpdates();

    verify(messagingTemplate).convertAndSend(eq("/topic/market/PETR4"), any(Object.class));
    verify(messagingTemplate).convertAndSend(eq("/topic/market/VALE3"), any(Object.class));
  }

  @Test
  void should_convert_ticks_to_decimal_prices_in_the_message() {
    var message = MarketUpdateMessage.from(snapshot("PETR4", 3050));

    assertThat(message.symbol()).isEqualTo("PETR4");
    assertThat(message.stats().last()).isEqualByComparingTo(new BigDecimal("30.50"));
    assertThat(message.stats().volume()).isEqualTo(100);
    assertThat(message.trades()).hasSize(1);
    assertThat(message.trades().getFirst().price()).isEqualByComparingTo("30.50");
    assertThat(message.candles()).hasSize(1);
  }

  private static MarketSnapshot snapshot(String symbol, long priceTicks) {
    var tracker = new MarketDataTracker(Symbol.of(symbol));
    tracker.record(
        new TradeExecuted(
            TradeId.generate(),
            Symbol.of(symbol),
            OrderId.generate(),
            OrderId.generate(),
            Price.of(priceTicks),
            Quantity.of(100),
            Instant.parse("2026-03-10T12:00:00Z")));
    return tracker.snapshot();
  }
}
