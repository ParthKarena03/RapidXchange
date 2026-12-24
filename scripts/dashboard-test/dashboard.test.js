// Runs the REAL dashboard (index.html) in jsdom against a fake STOMP client and checks the DOM.
const { JSDOM } = require('jsdom');
const fs = require('fs');
const assert = require('assert');
const HTML = fs.readFileSync(process.argv[2], 'utf8');

const sleep = ms => new Promise(r => setTimeout(r, ms));
let failures = 0, passed = 0;
async function test(name, fn) {
  try { await fn(); passed++; console.log('  ✓ ' + name); }
  catch (e) { failures++; console.log('  ✗ ' + name + '\n      ' + (e.message || e).split('\n').join('\n      ')); }
}

function boot() {
  const handlers = {};            // topic -> callback
  const subscribeLog = [];
  let client;
  class FakeClient {
    constructor(cfg) { this.cfg = cfg; this.connected = false; client = this; }
    activate() { setTimeout(() => { this.connected = true; this.cfg.onConnect(); }, 0); }
    subscribe(topic, cb) { subscribeLog.push(topic); handlers[topic] = cb; return { unsubscribe() {} }; }
  }
  const dom = new JSDOM(HTML, {
    runScripts: 'dangerously', pretendToBeVisual: true,
    beforeParse(w) {
      w.StompJs = { Client: FakeClient };
      w.SockJS = function () {};
      w.console = console;
    },
  });
  const w = dom.window, d = w.document;
  const $ = id => d.getElementById(id);
  return {
    w, d, $, handlers, subscribeLog,
    client: () => client,
    send: (topic, obj) => handlers[topic]({ body: JSON.stringify(obj) }),
    feedRows: () => [...d.querySelectorAll('#feedEl .fi')].map(r => [...r.children].map(c => c.textContent.trim())),
    close: () => dom.window.close(),
  };
}

const book = (symbol, bids, asks) => ({
  symbol,
  bids: bids.map(([price, q]) => ({ price, totalQuantity: q, orderCount: 1 })),
  asks: asks.map(([price, q]) => ({ price, totalQuantity: q, orderCount: 1 })),
  takenAt: new Date().toISOString(),
});

// Shape mirrors com.rapidxchange.adapter.ws.dto.MarketUpdateMessage exactly.
const T0 = Date.parse('2026-03-10T12:00:00Z');
const trade = (id, price, qty, secs, direction) =>
  ({ tradeId: id, price, quantity: qty, time: new Date(T0 + secs * 1000).toISOString(), direction });
const market = (symbol, trades, candles, stats) => ({
  symbol,
  stats: Object.assign({ last: 31.00, open: 30.00, high: 32.00, low: 29.00, vwap: 30.5, changePercent: 3.33, volume: 400, tradeCount: 4 }, stats),
  trades, candles, asOf: new Date(T0 + 90000).toISOString(),
});
const candle = (min, o, h, l, c, v) => ({ openTime: new Date(T0 + min * 60000).toISOString(), open: o, high: h, low: l, close: c, volume: v });

const TAPE = [ // newest first, as the server sends it
  trade('t4', 31.00, 100, 90, 'UP'), trade('t3', 29.00, 100, 65, 'DOWN'),
  trade('t2', 32.00, 100, 30, 'UP'), trade('t1', 30.00, 100, 5, 'FLAT'),
];
const CANDLES = [candle(0, 30.00, 32.00, 30.00, 32.00, 200), candle(1, 29.00, 31.00, 29.00, 31.00, 200)];

(async () => {
  console.log('Dashboard (real index.html in jsdom)');

  await test('boots without script errors and shows RapidXchange branding + author', async () => {
    const ui = boot(); await sleep(50);
    assert.strictEqual(ui.d.title, 'RapidXchange — Matching Engine');
    assert.strictEqual(ui.d.querySelector('.logo-name').textContent, 'RapidXchange');
    assert.match(ui.d.querySelector('.sbar').textContent, /Parth Karena/);
    assert.ok(!/athena/i.test(ui.d.documentElement.outerHTML), 'no Athena left in the page');
    ui.close();
  });

  await test('subscribes to BOTH the book and the market topic', async () => {
    const ui = boot(); await sleep(50);
    assert.deepStrictEqual([...ui.subscribeLog].sort(), ['/topic/books/PETR4', '/topic/market/PETR4']);
    ui.close();
  });

  await test('demo mode: shows simulated 24h stats and a VWAP placeholder', async () => {
    const ui = boot(); await sleep(50);
    assert.strictEqual(ui.$('sHigh').textContent, '39,12');       // the mock config
    assert.strictEqual(ui.$('sVwap').textContent, '—');
    assert.strictEqual(ui.$('demoBadge').style.display, '');
    ui.close();
  });

  await test('a real book WITHOUT trades shows dashes, not invented 24h numbers', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/books/PETR4', book('PETR4', [[30.00, 500]], [[30.50, 400]]));
    assert.strictEqual(ui.$('demoBadge').style.display, 'none');
    for (const id of ['sHigh', 'sLow', 'sVol', 'sVwap', 'sChg'])
      assert.strictEqual(ui.$(id).textContent, '—', id);
    assert.strictEqual(ui.$('chgPill').textContent, '—');
    ui.close();
  });

  await test('real market data replaces every simulated statistic', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/books/PETR4', book('PETR4', [[30.00, 500]], [[30.50, 400]]));
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    assert.strictEqual(ui.$('sLast').textContent, '31,00');
    assert.strictEqual(ui.$('sHigh').textContent, '32,00');
    assert.strictEqual(ui.$('sLow').textContent, '29,00');
    assert.strictEqual(ui.$('sVol').textContent, '400');
    assert.strictEqual(ui.$('sVwap').textContent, '30,50');
    assert.strictEqual(ui.$('sChg').textContent, '+3.33%');
    assert.strictEqual(ui.$('chgPill').textContent, '+3.33%');
    assert.match(ui.$('chgPill').className, /pos/);
    ui.close();
  });

  await test('"Último" is the last TRADE price and is not overwritten by the mid price', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    ui.send('/topic/books/PETR4', book('PETR4', [[30.00, 500]], [[30.50, 400]])); // mid = 30.25
    assert.strictEqual(ui.$('sLast').textContent, '31,00');
    assert.match(ui.$('sLast').className, /\bg\b/);                // newest trade was UP
    ui.close();
  });

  await test('a negative change is shown negative and red', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES, { changePercent: -2.5 }));
    assert.strictEqual(ui.$('sChg').textContent, '-2.50%');
    assert.match(ui.$('chgPill').className, /neg/);
    ui.close();
  });

  await test('the trade tape fills the activity feed, newest first, with tick-rule arrows', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    const rows = ui.feedRows();
    assert.strictEqual(rows.length, 4, 'simulated feed entries must be discarded');
    assert.deepStrictEqual(rows.map(r => r[2]), ['▲', '▼', '▲', '•']);
    assert.deepStrictEqual(rows.map(r => r[3]), ['31,00', '29,00', '32,00', '30,00']);
    assert.ok(rows.every(r => /Trade/.test(r[1])));
    ui.close();
  });

  await test('repeated pushes do not duplicate trades; only new ones are appended', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    assert.strictEqual(ui.feedRows().length, 4);
    ui.send('/topic/market/PETR4', market('PETR4', [trade('t5', 31.50, 50, 100, 'UP'), ...TAPE], CANDLES, { last: 31.5, tradeCount: 5 }));
    const rows = ui.feedRows();
    assert.strictEqual(rows.length, 5);
    assert.strictEqual(rows[0][3], '31,50');                        // newest on top
    ui.close();
  });

  await test('draws one candle per bucket (wick + body) and labels the chart', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    assert.strictEqual(ui.d.querySelectorAll('#spk rect').length, 2);
    assert.strictEqual(ui.d.querySelectorAll('#spk line').length, 2);
    assert.strictEqual(ui.$('spkLbl').textContent, 'Candles 1m · 2');
    assert.strictEqual(ui.$('spkRange').textContent, '29,00 – 32,00');
    // first candle closed above open → green; second also up
    assert.ok([...ui.d.querySelectorAll('#spk rect')].every(r => r.getAttribute('fill') === '#22C55E'));
    ui.close();
  });

  await test('a falling candle is drawn red', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, [candle(0, 32, 32, 29, 29, 100)]));
    assert.strictEqual(ui.d.querySelector('#spk rect').getAttribute('fill'), '#EF4444');
    ui.close();
  });

  await test('real trades but an EMPTY book renders the empty book, not stale simulated levels', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));   // all liquidity matched away
    ui.send('/topic/books/PETR4', book('PETR4', [], []));
    assert.strictEqual(ui.$('sLvl').textContent, '0B / 0A');
    assert.strictEqual(ui.$('sBid').textContent, '—');
    ui.close();
  });

  await test('while real data is flowing, the simulator injects no fake trades', async () => {
    const ui = boot(); await sleep(50);
    ui.w.Math.random = () => 0.99;   // makes the simulator's "random trade" branch certain, not lucky
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    await sleep(2300);               // > 3 simulator ticks (each ≈ 520ms) — the tick that injects a trade
    assert.strictEqual(ui.feedRows().length, 4);
    ui.close();
  });

  await test('switching symbol returns to demo numbers for a symbol with no real data', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    ui.d.querySelectorAll('.sym-t')[1].click();                       // VALE3
    assert.strictEqual(ui.$('sHigh').textContent, '69,45');           // VALE3 mock
    assert.strictEqual(ui.$('chgPill').textContent, '-0.42%');
    assert.ok(ui.subscribeLog.includes('/topic/market/VALE3'));
    ui.close();
  });

  await test('switching back shows the real candles immediately and re-lists the tape', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    ui.d.querySelectorAll('.sym-t')[1].click();
    ui.d.querySelectorAll('.sym-t')[0].click();
    assert.strictEqual(ui.d.querySelectorAll('#spk rect').length, 2);
    assert.strictEqual(ui.$('sHigh').textContent, '32,00');
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    assert.strictEqual(ui.feedRows().filter(r => /Trade/.test(r[1])).length >= 4, true);
    ui.close();
  });

  await test('market data for a symbol that is not selected is ignored on screen', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('VALE3', TAPE, CANDLES, { high: 99 }));
    assert.strictEqual(ui.$('sHigh').textContent, '39,12');           // PETR4 still demo
    ui.close();
  });

  await test('a malformed market message is survived, not fatal', async () => {
    const ui = boot(); await sleep(50);
    ui.handlers['/topic/market/PETR4']({ body: '{not json' });
    ui.send('/topic/market/PETR4', { symbol: 'PETR4' });              // no stats
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    assert.strictEqual(ui.$('sHigh').textContent, '32,00');
    ui.close();
  });

  await test('a symbol with zero trades (empty market message) keeps showing dashes', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/books/PETR4', book('PETR4', [[30.00, 500]], [[30.50, 400]]));
    ui.send('/topic/market/PETR4', market('PETR4', [], [], { last: null, open: null, high: null, low: null, vwap: null, changePercent: null, volume: 0, tradeCount: 0 }));
    assert.strictEqual(ui.$('sHigh').textContent, '—');
    assert.strictEqual(ui.$('sChg').textContent, '—');
    ui.close();
  });

  await test('after a disconnect + reconnect the dashboard RE-subscribes and returns to demo', async () => {
    const ui = boot(); await sleep(50);
    ui.send('/topic/market/PETR4', market('PETR4', TAPE, CANDLES));
    const before = ui.subscribeLog.length;
    ui.client().cfg.onDisconnect();
    assert.strictEqual(ui.$('demoBadge').style.display, '');
    assert.strictEqual(ui.$('sHigh').textContent === '32,00', true);  // stale until next render is acceptable...
    ui.client().cfg.onConnect();
    assert.strictEqual(ui.subscribeLog.length, before + 2, 'books + market re-subscribed');
    ui.close();
  });

  console.log(`\n${passed} passed, ${failures} failed`);
  process.exit(failures ? 1 : 0);
})();
