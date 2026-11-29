# AniList API constraints

Research for `.scratch/anikanso-v1-wayfinding/issues/01-anilist-api-constraints.md`. Checked on 2026-11-29.

Sources are marked:

- **[docs]**: AniList's own API docs at <https://docs.anilist.co>.
- **[schema]**: introspection of `https://graphql.anilist.co`, so the schema's own descriptions.
- **[probe]**: a request I sent to the live API on 2026-11-29, unauthenticated, against public data.
- **[unverified]**: inference or observation that no primary source confirms.

## 1. Rate limiting

| Fact | Source |
|---|---|
| The normal limit is **90 requests per minute**. | [docs] [Rate Limiting](https://docs.anilist.co/guide/rate-limiting) |
| The API is **"currently in a degraded state and is limited to 30 requests per minute"**, which the docs call "a temporary measure until the API is fully restored". No date or end is given. | [docs] same page |
| The live API sends `x-ratelimit-limit: 30` and `x-ratelimit-remaining: N` on every response. So the degraded limit is still in force today. | [probe] |
| Every response carries `X-RateLimit-Limit` and `X-RateLimit-Remaining`. | [docs], [probe] |
| CORS exposes `X-RateLimit-Limit, X-RateLimit-Remaining, X-RateLimit-Reset`. It does not expose `Retry-After`. That only matters to browsers. | [probe] (`access-control-expose-headers`) |
| If you go over the limit you get a **1-minute timeout**: HTTP **429**. During the timeout, responses carry `Retry-After` (seconds to wait) and `X-RateLimit-Reset` (a Unix timestamp), with `X-RateLimit-Remaining: 0`. The body is `{"data":null,"errors":[{"message":"Too Many Requests.","status":429}]}`. | [docs] |
| A separate **burst limiter** exists, with no published numbers. | [docs] |
| AniList is **not accepting requests to raise the rate limit**. | [docs] |
| During severe outages AniList may lower the limits further, or suspend the API. A suspension returns HTTP **403** with a GraphQL error ("The AniList API has been temporarily disabled…"). Announcements go out on the AniList Discord only. | [docs] [Considerations](https://docs.anilist.co/guide/considerations) |
| AniList may block an IP by hand when it sends too many requests. | [docs] Considerations |
| GraphQL errors can arrive with **HTTP 200**, so always check `errors`. | [docs] [Errors](https://docs.anilist.co/guide/graphql/errors) |
| An overly heavy query (5 nested connections of 25 to 50 items each) did not return a GraphQL error. Instead it returned **HTTP 524** (a Cloudflare origin timeout) with `Retry-After: 120`. | [probe] |
| `x-ratelimit-remaining` once dropped by 7 across a single request (from 29 to 22). Possible causes are heavier queries costing more than 1, or other traffic from the same IP. | [unverified] |

## 2. Query complexity, depth, page size

| Fact | Source |
|---|---|
| `Page(perPage:)`: "The amount of entries per page, **max 50**". Asking for `perPage: 100` is **silently clamped** to 50 (`pageInfo.perPage = 50`), with no error. | [schema], [probe] |
| `Page`: "Limited to a max depth of **5000 entries**", where depth is `page × perPage`. `page: 101, perPage: 50` returns HTTP 400 "Page depth exceeds maximum allowed for API requests (5000 entries)". | [schema], [probe] |
| A `Page` query may contain **only one** data field, plus `pageInfo`. | [docs] [Pagination](https://docs.anilist.co/guide/graphql/pagination) |
| `pageInfo.total` and `pageInfo.lastPage` are **inaccurate**. Rely only on `hasNextPage`. | [docs] Pagination |
| `MediaListCollection(perChunk:)`: "The amount of entries per chunk, **max 500**". Asking for `perChunk: 1000` is **silently clamped** to 500 (500 entries, `hasNextChunk: true`). | [schema], [probe] |
| `MediaListCollection` with **no** `chunk` or `perChunk` returned the **whole list in one response**: 1,431 entries, `hasNextChunk: false`, for a user with about 1,400 anime. | [probe] |
| Neither the docs nor the schema publish a query complexity or depth limit, and no probe hit one: nesting `relations { nodes { … } }` 15 levels deep succeeded. In practice the limits are the 50/500/5000 caps above plus origin timeouts (524). | [docs], [probe]; any hidden limit is [unverified] |

## 3. OAuth

All of this comes from [Authentication: Getting Started](https://docs.anilist.co/guide/auth/),
[Authorization Code Grant](https://docs.anilist.co/guide/auth/authorization-code) and
[Implicit Grant](https://docs.anilist.co/guide/auth/implicit) [docs].

- OAuth2 offers **two grants**: the **Authorization Code Grant** (`response_type=code`, then a `POST
  https://anilist.co/api/v2/oauth/token` with `client_secret`) and the **Implicit Grant** (`response_type=token`). In
  the implicit grant the JWT `access_token` comes back in the redirect URI's **URL fragment**.
- AniList's own advice: use **implicit for websites and mobile apps**, where the secret can't be stored safely, and
  authorization code for servers.
- **No PKCE** is documented. The code grant needs the `client_secret`, so a public client such as AniKanso should use
  the implicit grant.
- **Scopes are not supported.** A token gives "(almost) full access" to the user's data.
- **Access tokens last 1 year** from the moment they are issued.
- **Refresh tokens are not supported.** When a token expires, the user has to authenticate again.
- **One redirect URL per client.** It is set in the developer settings, and in the code grant the request's
  `redirect_uri` "must exactly match" it. The implicit request doesn't send a `redirect_uri` at all: AniList redirects
  to the configured one. The URL can be any valid URI, **custom schemes included**.
- **PIN flow:** set the client's redirect URL to `https://anilist.co/api/v2/oauth/pin`. After approving, the user sees
  the token and pastes it into the app. This works with both grants. Because a client has only one redirect URL, a
  PIN client can't also use a custom-scheme redirect. Two flows mean two clients, each with its own client ID.
  [docs]; the two-clients conclusion is inferred.
- Clients can't be deleted once created. [docs]

## 4. Can a sync fetch only what changed?

Schema facts [schema]:

- `MediaList` has `updatedAt: Int` ("When the entry data was last updated") and `createdAt: Int`. Both are Unix
  seconds.
- `MediaListSort` includes `UPDATED_TIME`, `UPDATED_TIME_DESC`, `ADDED_TIME` and `ADDED_TIME_DESC`.
- The `MediaList` arguments, both top-level and in `Page.mediaList`, and the `MediaListCollection` arguments have
  **no `updatedAt` filter**: no `updatedAt_greater` or anything like it. The only date filters are `startedAt_*` and
  `completedAt_*`, which are the user's fuzzy watch dates, not change markers.
- `MediaListCollection` returns `lists`, `user` and `hasNextChunk`. It has no version, ETag or change token.
- `User.updatedAt` exists ("When the user's data was last updated"). I haven't checked whether a list edit bumps it.
  [unverified]
- `ListActivity` has `createdAt` but no stable link to a deletion, and activities can be deleted or merged.
  [schema]; its use as a change log is [unverified]

Probe [probe]: `Page(perPage:50){ mediaList(userId:…, type:ANIME, sort:UPDATED_TIME_DESC){ id mediaId updatedAt } }`
works and returns entries newest-updated first.

Conclusion:

- **Partly.** Additions and edits can be synced incrementally: page through `Page.mediaList(userId, type,
  sort: UPDATED_TIME_DESC)` and stop at the first entry whose `updatedAt` is at or before the last sync's high-water
  mark.
- That walk is capped at **5,000 entries**, the `Page` depth limit. That's enough for a delta, not for a first full
  sync of a large library.
- **Deletions are invisible.** A deleted entry simply disappears and leaves no tombstone. So a periodic **full fetch**
  is still needed to reconcile removals. The cheapest full fetch is one `MediaListCollection` request per media type
  without `chunk`: 2 requests in all, or chunks of 500 if that times out.
- There is no server-side change token, so an exact differential sync isn't possible. [schema]; the conclusion is
  inferred.

## Implications for AniKanso

1. **Budget for 30 req/min, not 90.** Throttle on the client using `X-RateLimit-Remaining`. On a 429, wait out
   `Retry-After` (or until `X-RateLimit-Reset`) and expect a whole minute of lockout, so never retry in a tight loop.
   Treat a 403 "API disabled" and a 524 as backing-off states, not as errors in the data.
2. **Check `errors` on every response, whatever the HTTP status.** Clamping (`perPage` to 50, `perChunk` to 500) is
   silent, so stop on `hasNextPage` / `hasNextChunk`, never on the item count you asked for.
3. **Library sync:** a full pull is `MediaListCollection` per type (ANIME, MANGA), unchunked or with `perChunk: 500`.
   The delta pull is `Page.mediaList(sort: UPDATED_TIME_DESC)` back to the stored high-water `updatedAt`. Schedule a
   full reconcile now and then to catch deletions. Library size, not the rate limit, decides when to chunk.
4. **Outbox:** mutations count against the same 30/min. Batch or merge queued edits per entry before sending, and pace
   them with the same limiter as reads.
5. **Login:** use the **implicit grant** with a custom-scheme redirect (for example `anikanso://auth`). There's no
   secret and no PKCE, and the token comes back in the URL fragment. Store a token that lasts one year and has **no
   refresh**: record `issued_at` and prompt for login again before the year is up, or when a request returns 401. The
   desktop app has no deep links (ADR-0048), so it needs either the **PIN flow** on a separate AniList client (one
   redirect URL per client) or a loopback listener. Note that a loopback `http://127.0.0.1:<port>` redirect has to
   match exactly, so the port must be fixed. [unverified] that AniList accepts loopback redirects.
6. **Hygiene:** expect AniList to block abusive IPs, and send a descriptive `User-Agent`. The docs don't require one.
   [unverified] whether AniList uses it.
