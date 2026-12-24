# Dashboard test

Loads the real `index.html` in [jsdom](https://github.com/jsdom/jsdom), replaces the STOMP client with a
fake one, pushes WebSocket messages shaped exactly like `BookUpdateMessage` / `MarketUpdateMessage`, and
asserts on the resulting DOM (statistics, candles, trade tape, demo/live switching, reconnect).

```bash
make ui-test        # or: cd scripts/dashboard-test && npm install && npm test
```

Requires Node 18+. No browser, no running engine and no Docker are needed.
