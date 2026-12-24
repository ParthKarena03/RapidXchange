# ADR-008: Market data derivado dos eventos `TradeExecuted`, publicado como snapshot imutável

**Status:** Accepted

**Date:** 2026-11-18

---

## Contexto

O motor produzia trades, mas não os expunha como dado de mercado: não havia último preço, máxima/mínima,
volume, VWAP, fita de negócios (_trade tape_) nem candles. O dashboard exibia esses números a partir de
constantes embutidas no HTML — valores inventados que não refletiam nenhuma execução real.

Restrições que moldam a solução:

- O hot path de matching (ADR-003) tem meta de p99 < 100 µs. Qualquer cálculo adicional nessa thread precisa ser
  barato e **nunca** pode lançar exceção: a ordem já casou, e rejeitá-la depois deixaria o book e o event log em
  desacordo.
- O domínio não conhece frameworks (ADR-001) e preços são `long` em ticks (ADR-006).
- O estado deve sobreviver a restart, e o event store já guarda cada `TradeExecuted` com preço, quantidade e
  timestamp originais (ADR-002).
- O cliente que acabou de receber o ack de `place()` deve conseguir ler estatísticas que já incluam o seu trade —
  a mesma garantia que o snapshot do book já oferece.

## Decisão

Decidimos derivar o market data **exclusivamente dos eventos `TradeExecuted`**, em um componente de domínio puro,
e publicá-lo como snapshot imutável, espelhando o padrão de `OrderBook` / `OrderBookSnapshot`:

1. **`MarketDataTracker`** (domínio, `java.*` apenas) — _single-writer_, uma instância por símbolo, de propriedade
   da thread de matching. Mantém candles de 1 minuto, a fita (últimos 100 trades) e totais da janela.
2. **Janela móvel de 24 h ancorada no último trade**, não no relógio. Um mercado ocioso mantém suas últimas
   estatísticas em vez de zerá-las silenciosamente. Memória limitada a 1.440 candles por símbolo.
3. **Totais incrementais**: volume, notional e contagem são somados na chegada e subtraídos na expiração do
   bucket; máxima/mínima são extremos correntes, re-varridos (≤ 1.440 buckets) só quando um bucket que expira
   continha um deles. `snapshot()` custa ≈ 1 µs (p50) mesmo com a janela cheia.
4. **Aritmética saturada**: overflow satura em vez de lançar. Após a primeira saturação o tracker recalcula os
   totais a partir dos buckets, pois a subtração deixa de ser exata.
5. **Publicação antes do despacho de I/O**, junto ao `snapshotCache` do book. Falhas no market data são
   capturadas e logadas; nunca chegam ao chamador.
6. **Recuperação por replay do log**: no restart, o `TradeExecuted` _persistido_ alimenta o tracker — com o
   `tradeId` e o timestamp originais. Os trades re-derivados pelo replay das ordens são descartados, pois
   carregariam o horário do restart.
7. **Porta de entrada `GetMarketDataUseCase`**, implementada pelo `DisruptorMatchingEngine`, consumida por
   `MarketDataController` (REST) e `MarketDataStreamingService` (WebSocket `/topic/market/{SYMBOL}`).

A fita informa a **direção do preço** (`UP`/`DOWN`/`FLAT`, _tick rule_), e não o lado agressor: `TradeExecuted`
não registra quem foi o agressor, e alterar o evento propagaria mudança a Avro, Postgres e gRPC.

## Consequências

### Positivas
- Estatísticas reais substituem os números simulados do dashboard.
- Nenhuma mudança de schema, de evento ou de migration; a feature é puramente aditiva.
- Domínio testável sem Spring: teste diferencial contra recálculo _brute-force_ após cada trade aleatório.
- Mesmo modelo de concorrência do book — sem locks novos, sem estado compartilhado mutável.

### Negativas / trade-offs
- Um mercado ocioso há mais de 24 h continua exibindo estatísticas "de 24 h" do último pregão. É intencional e
  documentado (`asOf` indica o instante do último trade).
- Trades mais antigos que a janela no momento da chegada são ignorados.
- Sem lado agressor na fita (ver acima).
- Os snapshots são recalculados a cada ordem que gera trade (≈ 1 µs) e empurrados por polling a 500 ms.

### Neutras / a observar
- Só candles de 1 minuto; intervalos maiores podem ser agregados a partir deles sem mudar o modelo.
- Se o custo de `snapshot()` passar a pesar no p99, o ponto natural de otimização é coalescer a publicação por
  _batch_ do Disruptor — ao custo de perder a garantia de leitura-do-próprio-write.

## Alternativas consideradas

| Alternativa | Por que descartada |
|-------------|-------------------|
| Consultar `order_events` no Postgres a cada requisição | Latência e carga no event store para um dado lido a cada 500 ms por cada cliente. |
| Projeção em Redis alimentada pelo Kafka | Adiciona consistência eventual e uma dependência de leitura; quebra a garantia de leitura-do-próprio-write. |
| Recalcular por varredura a cada snapshot (O(janela)) | Medido em ≈ 10 µs (p50) / 25 µs (p99) com janela cheia — custo relevante demais para a thread de matching. |
| Janela ancorada no relógio de parede | Exigiria um gatilho de tempo para expirar buckets; um mercado ocioso exibiria zeros. |
| Adicionar o lado agressor a `TradeExecuted` | Propaga a mudança a Avro, Postgres, gRPC e ao replay; fora do escopo desta decisão. |

## Referências

- [ADR-001](ADR-001-hexagonal-architecture.md) — Arquitetura hexagonal
- [ADR-002](ADR-002-event-sourcing-cqrs.md) — Event sourcing e CQRS
- [ADR-003](ADR-003-disruptor-virtual-threads.md) — Disruptor, single-writer
- [ADR-006](ADR-006-long-ticks-bigdecimal.md) — `long` em ticks, `BigDecimal` na borda
