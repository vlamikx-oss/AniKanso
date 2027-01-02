# 0031. Apollo default engines, no Ktor engine bridge

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0040, amended 2026-12-19 by the Template residue ticket
and by ADR-0078 (below), amended 2026-12-22 and 2027-01-02 (below)

## Context
`apollo-engine-ktor` for Apollo 5 exists only as 1.0.0-alpha.0. The user wants zero platform-specific network code.

## Decision
Apollo uses its default engine and Ktor picks its engine from per-target dependencies. Both end up on OkHttp on Android and desktop. One `NetworkConfig` in `core:network` feeds Ktor plugins and Apollo interceptors. Tests use `MockEngine` and `QueueTestNetworkTransport`.

## Consequences
Two HTTP clients configured from one place. Revisit when apollo-engine-ktor goes stable (catalog comment + Renovate).

## Amendment (2026-12-19): Template residue
AniList has no REST API, so the Ktor client lost the REST calls it was set up for. It stays as the client Coil loads
pictures through (ADR-0026), trimmed to what that needs:
- **Gone:** `NetworkConfig.restUrl`, the `defaultRequest` that put it in front of relative paths, content negotiation
  and the kotlinx-json bridge. `configureFrom` becomes internal, since no `data` Layer's test applies it any more.
- **Kept:** the User-Agent, the timeouts, the retry of idempotent requests (with `HttpRetryTest`) and the request log.
- **Not Coil's OkHttp fetcher.** It would let Ktor go, but OkHttp isn't visible from common code. The image loader's
  binding would move to `androidMain` and `jvmMain`, against this ADR's "no platform-specific network code", and a
  later iOS target would bring Ktor back.

Apollo talks to `https://graphql.anilist.co`. `core:network`'s schema is AniList's, downloaded by
`downloadServiceApolloSchemaFromIntrospection` from the same URL and committed:
- **Refreshed by hand,** when an operation needs a field the file lacks. A scheduled job that opens a pull request
  was weighed: it would need a token other than `GITHUB_TOKEN` to trigger CI, for a schema that changes rarely and
  mostly by adding fields.
- **Checked against the live schema.** A `ci*` task downloads the live schema into `build/` and compiles every
  operation against it, failing with an `[AF-…]` message that names the operation and the field. It runs in
  `ciRelease` and in the weekly `watch` workflow (ADR-0078). It never runs in `ciCheck`, where a change or an outage
  on AniList's side would fail unrelated pull requests.
- **AniList's work, not ours.** `REUSE.toml` gives the file AniList's copyright under a `LicenseRef` to AniList's API
  terms, not the project's GPL.

## Amendment (2026-12-22): how the live schema is checked, and what an outage does
- **`checkLiveSchema`,** in `core:network`, downloads the schema by introspection and validates every operation and
  fragment against it with `apollo-ast`. A second Apollo service would generate a second set of models only to
  validate. A failure is `[AF-RELEASE-08]`.
- **While AniList isn't answering** (a timeout, a refused connection, a 5xx, or a 403 "API disabled"), `ciWatch` passes
  with a warning, since an outage isn't a change on AniList's side. `ciRelease` fails, and the release waits.
- **A 429** is waited out once, as `Retry-After` says. A second one counts as not answering.
- **Any other answer** that isn't a schema fails both, so the weekly run can't go on passing without a check.
- **`-Panikanso.liveChecks.skipOnOutage=false`** makes an outage fail `ciWatch` too (ADR-0060).

## Amendment (2027-01-02): each network has connections of its own
OkHttp keeps a connection open for the next request. One that was opened on a network that is gone still looks open, so
the next request went out on it and waited for the whole timeout.
- **After a change of the network,** both Apollo clients make a new default engine, and the old one lets go of its idle
  connections. Requests in flight on it go on.
- **A few lines for each platform** build its `OkHttpClient`, an exception to "zero platform-specific network code". `DefaultHttpEngine(timeoutMillis)` can't be used: all the
  engines it makes share one connection pool.
- **Pictures are left as they were.** Ktor's client, which Coil loads them through, keeps its connections.
