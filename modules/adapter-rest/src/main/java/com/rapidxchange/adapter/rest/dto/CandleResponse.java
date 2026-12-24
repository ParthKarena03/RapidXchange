package com.rapidxchange.adapter.rest.dto;

import com.rapidxchange.trading.domain.Price;
import com.rapidxchange.trading.domain.marketdata.Candle;
import com.rapidxchange.trading.domain.marketdata.MarketSnapshot;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

/**
 * One-minute OHLC candle.
 *
 * @param openTime start of the one-minute bucket (UTC)
 * @param volume quantity traded in the bucket, in lots
 * @param trades number of trades in the bucket
 */
public record CandleResponse(
    Instant openTime,
    BigDecimal open,
    BigDecimal high,
    BigDecimal low,
    BigDecimal close,
    long volume,
    int trades) {

  private static final BigDecimal TICK_DIVISOR = BigDecimal.valueOf(100);

  /** Every candle in the snapshot, oldest first. */
  public static List<CandleResponse> listFrom(MarketSnapshot snapshot) {
    return snapshot.candles().stream().map(CandleResponse::from).toList();
  }

  private static CandleResponse from(Candle c) {
    return new CandleResponse(
        c.openTime(),
        toPrice(c.open()),
        toPrice(c.high()),
        toPrice(c.low()),
        toPrice(c.close()),
        c.volumeLots(),
        c.tradeCount());
  }

  private static BigDecimal toPrice(Price p) {
    return BigDecimal.valueOf(p.ticks()).divide(TICK_DIVISOR, 2, RoundingMode.UNNECESSARY);
  }
}
