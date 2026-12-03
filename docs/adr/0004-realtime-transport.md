# 0004. Real-time transport: SSE vs WebSocket (Sente)

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

The dashboard shows live leaderboards and split updates during a race. Clients
are read-only observers: they mirror server state locally and then time travel,
filter, sort, and inspect charts without further round-trips. The only traffic
is server-to-client push, plus occasional low-frequency client actions over
normal HTTP. We need a transport for the push.

## Decision Drivers

- Simplicity and operational cost
- Support for one-way vs two-way messaging
- Reconnect and resync behavior
- Clojure and ClojureScript support

## Considered Options

1. Server-Sent Events (SSE)
2. WebSocket via Sente
3. Polling

## Decision

Use Server-Sent Events for the live feed. It is one-way push with reconnect,
which matches the read-only observer model.

Conditions:

- Authenticate with cookie sessions, or use a fetch-based SSE client, since the
  native `EventSource` cannot set an `Authorization` header.
- Deploy behind HTTP/2 and configure proxies to disable response buffering; send
  a heartbeat comment every 15 to 30 seconds so idle connections are not dropped.
- Deltas carry per-race sequence numbers; the server sends a snapshot on connect
  and a fresh snapshot when a gap is detected.
- Keep the feed behind a single re-frame effect/event boundary so the transport
  stays swappable.

Revisit this decision if clients need frequent client-to-server realtime
messages, or high-rate GPS tracking with backpressure, on many concurrent
clients. In that case move to WebSocket via Sente.

## Consequences

### Positive

- Simple to operate; works over plain HTTP and reconnects natively.
- `Last-Event-ID` gives resume for free when deltas carry sequence numbers.
- Fits the read-only dashboard model without a stateful connection protocol.

### Negative

- One-way only; client actions go over normal HTTP requests.
- Native `EventSource` cannot send auth headers; requires cookie auth or a
  polyfill.
- Requires proxy buffering control and HTTP/2 to avoid connection limits.

### Neutral

- Multi-node fan-out needs a shared message bus, as it would with WebSocket.

## Links

- Related ADRs: 0001 (wire format), 0009 (live state contract)
- References: https://github.com/ptaoussanis/sente
