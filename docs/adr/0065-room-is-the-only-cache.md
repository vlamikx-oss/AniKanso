# 0065. Room is the only cache, no Apollo normalized cache

Status: accepted (2026-12-12), amends ADR-0007; amended 2026-12-22 and 2026-12-28 (below)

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

## Amendment (2026-12-22): the JSON library, and one place that checks a row's TTL
- `kotlinx-serialization-json`, in `core:database`, writes and reads the columns that hold JSON, such as a media's
  genres. It has the version of `kotlinx-serialization-core`, which the app already uses, so it stays in
  `gradle/libs.versions.toml` (ADR-0029). It adds nothing to minSdk or to the desktop's Java runtime.
- A row fetched one at a time checks its TTL in `core:database`'s `cached`, which every repository calls, and not in
  each repository. The TTLs are in `CacheTtl`, next to it. The state it gives out, `Cached`, is in `core:common`, so
  that a `domain` interface can name it.

## Amendment (2026-12-28): JSON that belongs to a title
- A part of Media details that is only shown, such as the stats, is JSON in `media_section`, by title and part, and not a
  `snapshot` row. It goes when its title goes, so the logout that deletes adult titles needs no rule for it. What can't be
  read counts as missing, as for a snapshot.
