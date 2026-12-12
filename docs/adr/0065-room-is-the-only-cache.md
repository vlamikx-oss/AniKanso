# 0065. Room is the only cache, no Apollo normalized cache

Status: accepted (2026-12-12), amends ADR-0007

## Context
ADR-0007 says the Apollo normalized cache is memory-only. No normalized cache is configured: in Apollo 5 it is a
separate artifact with a compiler plugin, so even the memory cache would be a new dependency. AniKanso's UI reads Room
only, and the network only fills it. A normalized cache would hold a second copy of the same data, one the outbox's
optimistic edits never reach. It also doesn't deduplicate requests that are already in flight. Apollo's SQLite cache
was rejected too: it is a second SQL stack, it does its own pagination outside Paging 3 (ADR-0054), and it would be a
second owner of media data.

## Decision
- Room is the only cache. Apollo runs without a normalized cache, in memory or on disk.
- Freshness lives in Room: a `fetchedAt` on rows fetched one at a time and on `remote_keys`, checked against a TTL
  per kind of data. A paged list checks it in `RemoteMediator.initialize()`, any other row in its repository.
- Data the UI mutates, joins or filters on gets a table. Display-only data is stored as a serialised snapshot row with
  its `fetchedAt`.

## Consequences
ADR-0007's "the Apollo normalized cache is memory-only" no longer holds. Adding a normalized cache later takes a new
ADR and a dependency. Every repository writes its responses into Room before the UI sees them.
