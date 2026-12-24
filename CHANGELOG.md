# Changelog

All notable changes to RapidXchange are documented here.

## [Unreleased] — 2026-11-18

Author: **Parth Karena**

### Added — Real-Time Market Data

- **Market data engine** derived from executed trades: last price, rolling-24h open / high / low,
  VWAP, change and change %, volume and trade count. See
  [ADR-008](docs/adr/ADR-008-market-data-derivado-de-trades.md).
- **Trade tape** (newest first, last 100 trades) with price direction (`UP` / `DOWN` / `FLAT`).
- **One-minute OHLC candles** (last 120 per symbol).
- **REST**: `GET /api/v1/markets/{symbol}/stats`, `/trades?limit=`, `/candles?limit=`.
- **WebSocket**: `/topic/market/{SYMBOL}` (stats + latest trades + candles, every 500 ms; configurable with
  `rapidxchange.ws.market-push-interval-ms`).
- **Dashboard**: real High / Low / Volume / VWAP / Change, a candlestick chart and a live trade tape replace
  the hard-coded simulated figures whenever a symbol has real trades.
- Market data survives restarts: it is rebuilt from the persisted `TradeExecuted` events with their original
  timestamps and trade ids.
- Smoke test (`scripts/smoke.sh`) now covers the market-data endpoints.

### Changed

- **Project renamed from "Athena Matching Engine" to RapidXchange.** Java packages are now
  `com.rapidxchange.*`; Maven artifacts are `rapidxchange-*`; the database, Prometheus metrics
  (`rapidxchange_*`), Grafana dashboard and configuration keys follow the new name.
- Whole code base formatted with the pinned google-java-format so `spotless:check` passes at `verify`.
- Documentation rewritten.

### Fixed

- Non-numeric query parameters (e.g. `?limit=abc`) now return **400** instead of 500.
- Dashboard: after a WebSocket disconnect/reconnect the page now re-subscribes to its topics (previously the
  stale subscription map prevented it, leaving the live view silent until a full page reload).
- Dashboard: "Last" now shows the last trade price when trades exist, instead of the mid price.

## [0.1.0]

Initial release (Athena Matching Engine): hexagonal matching engine with LMAX Disruptor, event sourcing,
REST / gRPC / WebSocket adapters, Kafka, Redis, PostgreSQL and an observability stack.
