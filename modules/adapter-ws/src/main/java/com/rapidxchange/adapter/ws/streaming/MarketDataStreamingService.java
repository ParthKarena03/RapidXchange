package com.rapidxchange.adapter.ws.streaming;

import com.rapidxchange.adapter.ws.dto.MarketUpdateMessage;
import com.rapidxchange.trading.application.port.inbound.GetMarketDataUseCase;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Periodically pushes market data (statistics, trade tape, candles) to WebSocket STOMP subscribers.
 *
 * <p>Every symbol that has traded at least once is pushed every {@code
 * rapidxchange.ws.market-push-interval-ms} milliseconds (default 500ms). A symbol with resting
 * orders but no trades has no market data and is not pushed — its book still streams on {@code
 * /topic/books/{SYMBOL}}.
 *
 * <p>STOMP topic: {@code /topic/market/{SYMBOL}}.
 *
 * <p>Like {@link BookStreamingService}, this polls an immutable snapshot rather than being driven
 * by events, so the single-writer matching thread never touches the WebSocket layer. Each push
 * carries the complete current state, so a client that connects mid-stream is fully up to date
 * after one interval — no replay or catch-up protocol is needed.
 */
@Service
public class MarketDataStreamingService {

  private static final Logger log = LoggerFactory.getLogger(MarketDataStreamingService.class);

  private final GetMarketDataUseCase marketDataUseCase;
  private final SimpMessageSendingOperations messagingTemplate;

  public MarketDataStreamingService(
      GetMarketDataUseCase marketDataUseCase, SimpMessageSendingOperations messagingTemplate) {
    this.marketDataUseCase = Objects.requireNonNull(marketDataUseCase);
    this.messagingTemplate = Objects.requireNonNull(messagingTemplate);
  }

  @Scheduled(fixedDelayString = "${rapidxchange.ws.market-push-interval-ms:500}")
  public void pushMarketUpdates() {
    var snapshots = marketDataUseCase.getAllMarketData();
    if (snapshots.isEmpty()) return;

    snapshots.forEach(
        (symbol, snapshot) -> {
          try {
            messagingTemplate.convertAndSend(
                "/topic/market/" + symbol, MarketUpdateMessage.from(snapshot));
          } catch (Exception ex) {
            log.warn("Failed to push market data for symbol {}", symbol, ex);
          }
        });
  }
}
