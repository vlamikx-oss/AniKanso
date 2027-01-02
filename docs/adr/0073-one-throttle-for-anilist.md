# 0073. One throttle for AniList's rate limit

Status: accepted (2026-12-13), amended 2026-12-13 by the Media details data ticket and the Verify AniList mutation
behaviour with a token ticket, and on 2026-12-20, 2026-12-22, 2026-12-23, 2026-12-30 and 2027-01-02 (below)

## Context
AniList allows 30 requests a minute today. Its docs say 90, lowered "temporarily". The limit counts each top-level
field of a request, not each request. Aliasing therefore saves round trips but no budget, and one error nulls every
aliased field (ADR-0066).
- Every response carries `X-RateLimit-Limit` and `X-RateLimit-Remaining`.
- Over the limit, AniList answers 429 and locks the client out for a minute, sending `Retry-After`. It also runs a
  burst limiter whose numbers aren't published.
- An overloaded origin answers 524 with `Retry-After`. A disabled API answers 403.
- Some single bad requests are answered 500 while everything else works.
- AniList doesn't say whether it counts per IP or per token, so another client may be spending the same budget.

Every Feature reaches AniList through the one Apollo client in `core:network` (ADR-0031). Its callers are screens,
paging, search, the online-only writes, the Outbox (ADR-0066) and the Sync's steps (ADR-0067, ADR-0072). Without one
gate, a fast scroll through Discover and an Outbox backlog together can lock the app out.

## Decision
- **One throttle.** It is an Apollo interceptor on the one `ApolloClient` in `core:network`, and every AniList request
  passes through it. One per process is enough: WorkManager runs in the app's process, and the desktop runs one
  instance (ADR-0071). Image downloads are left out: Coil fetches them on Ktor from AniList's CDN.
- **One top-level field per operation.** Every AniList operation has exactly one top-level field, and a check enforces
  it. A request then costs one unit, so the throttle never parses a query. Fields nested under that one field cost
  nothing more.
- **Counting.** The throttle never sends more requests than the limit allows:
  - no more than the limit in any 60 seconds, by its own record of send times;
  - no more than the last `X-RateLimit-Remaining` allows.

  The limit itself is read from `X-RateLimit-Limit`.
- **Two lanes.**
  - **Now** is for anything a person is waiting for or looking at:
    - a screen's load and refresh, paging and search;
    - the online-only writes, the login check and the first Sync after login;
    - a Sync or flush a person started: pull-to-refresh, Ctrl+R, "Sync now" or "Sync and log out".
  - **Later** is everything automatic: the Outbox's own flushes, automatic Syncs and the favourites step.

  Now always goes first. Later sends only while more than a third of the limit remains (10 today), so a screen always
  has budget. Within a lane, the first request in goes out first. A request cancelled while it waits spends nothing.
- **A 429** holds both lanes until `Retry-After`. Without it, the throttle waits until `X-RateLimit-Reset`, or 60
  seconds.
  - The request that got the 429 is sent again afterwards, so callers see a slow request, not an error.
  - On screen, shown content stays as it is.
  - A screen with nothing cached adds a countdown under its spinner: "AniList asked us to wait · 0:42".
  - Pull-to-refresh keeps its indicator until the Sync ends.
  - There is no app-wide banner.
- **AniList not answering** means a 502, 503, 504 or 524, or AniList's 403 "API disabled".
  - It pauses Later for `Retry-After`, or else for 2 minutes, doubling up to 30 while it lasts. Any successful answer
    ends the pause.
  - A Now request fails at once with the reason "AniList isn't answering". Cached content stays.
  - A 500 fails only its own request.
  - The Outbox treats every 5xx as temporary (ADR-0066).
- **What a failed load shows.** A screen with nothing cached says "You're offline", "AniList isn't answering" or
  "Couldn't load".
- **Identical queries in flight share one answer.** They are matched on the operation and its variables. Mutations
  are never shared.
- **A refused token** is recognised in the interceptor, which reports it to `TokenSource`. `auth` then marks the Session
  lapsed (ADR-0069).
  - The request isn't retried, and the Outbox keeps its Pending edits.
  - A token past its expiry is never sent.
  - A refused token is an HTTP 400 whose error message is "Invalid token", and it is never sent again (amended below).

## Considered options
- **Aliasing several queries into one request**, as the AniHyou audit proposed, costs the same budget in fewer round
  trips. But one error loses every result, and the cost of a request would vary.
- **Failing a 429 at once with Retry** doesn't help, because Retry can't succeed until the lockout ends.
- **A third lane for the Outbox** adds ordering to test for little gain.
- **No reserve** would let an Outbox backlog hold a screen for a minute.

## Consequences
- **429s become rare.** The app's own traffic stays under the limit. A 429 means another client on the same network
  or account, the burst limiter, or a lowered limit.
- **A new check.** When the throttle is built, the one-top-level-field rule becomes an `AF-` check, and
  `docs/RULES.md` is regenerated. Media details loads the top of its page in one request and all its lazy sections
  in one more, each with the sections nested under its one `Media` field (amended below).
- **Backlogs drain slowly.** With the user idle, Later gets about 20 requests a minute, so 50 offline edits take about
  2½ minutes to send.
- **A restored limit applies at once.** If AniList goes back to 90 a minute, the app uses it, and the reserve grows to
  30, without a release.
- **New error cases.** `AppError` gains the "not answering" cases that screens tell apart. The lockout is a flow, not
  an `AppError` case (see the 2026-12-20 amendment).

## Amendment (2026-12-13): Media details data
The Consequences said Media details loads each of its sections with a request of its own. That followed from dropping
aliases, but nesting is not aliasing: fields nested under one top-level field cost nothing more, as the Decision says.
A probe of `graphql.anilist.co` confirmed it: one `Media(id)` with characters, staff, relations, stats and rankings
nested inside spent one unit of `X-RateLimit-Remaining`.
- **Media details** sends one `Media(id)` for the top of the page when it opens, and one more `Media(id)` with every
  lazy section nested inside when the first section nears the viewport. A visit costs 2 units, not 5, so a person can
  open about 15 titles a minute before the limit, not 6.
- **The character, staff and studio pages** each send one request when they open, with the first page of every tab
  nested inside.
- **Coupling.** One error loses every section of that request, so one Retry covers them all. That is accepted for
  read-only sections that load together.

The Decision is unchanged: every operation still has exactly one top-level field.

## Amendment (2026-12-13): Verify AniList mutation behaviour with a token
The Decision left open what marks a refused token. A token revoked on AniList was then sent to `graphql.anilist.co`.
- **What AniList answers.**
  - A revoked token gets HTTP 400 with `data: null` and one error, message "Invalid token". A malformed token gets
    the same answer.
  - A request with no token that asks for a Viewer-only field gets HTTP 401 instead, message "Unauthorized.".
- **The match.** The interceptor reports a refused token when a response is an HTTP 400 with an "Invalid token" error.
  The status alone isn't enough, because a rejected save is also a 400 (ADR-0066).
- **A 401 isn't a refused token.** It means the app sent a Viewer-only request without a token: a bug, which fails
  only that request.
- **A refused token is never sent again.** AniList refuses every request that carries one, public ones too: a
  `Media(id)` sent with the revoked token got the same 400.
  - Once the Session lapses, requests go out without a token, so the Catalogue still loads as it does for a Guest.
  - The request that met the refusal still isn't retried.
- **Rate headers with a token** count each top-level field, against the same limit of 30, as the Context says.

## Amendment (2026-12-20): the lockout, new errors and the lane
- **The lockout is a flow, not an error.** `core:common`'s `AniListLockout` gives screens the time a 429 ends, for the
  countdown "AniList asked us to wait · 0:42". A request held by the lockout waits; it doesn't fail.
- **`AppError` gains** `NotAnswering`, `TokenRefused`, `Unauthorized` and `Validation` (with `InvalidId` and `Other`).
  A timeout is `Network`.
- **The lane travels with the request.** A remote data source takes the lane as a parameter and sets it as an Apollo
  `ExecutionContext` element. A deduplicated request shared by a Now caller goes Now.

## Amendment (2026-12-22): requests that need the token
A request marked `asViewer()` is never sent without a token. When there is none at the moment it would go out, it fails
as one with a refused token does. It is for what AniList also answers a Guest, only without what is private, such as
someone's Library. Every other request still goes out as a Guest's.

## Amendment (2026-12-23): a login's check is never shared
A request sent `withCandidateToken`, which checks a new token before the login (ADR-0069), shares its answer with no
identical query in flight: the answer says whose token it was.

## Amendment (2026-12-30): the favourites behind a refresh of Profile go Later
Pulling down on Profile asks for the stats in Now, which is what the person waits for. It also fetches the favourites
again, for one that was added on AniList's site, and those go Later: that screen shows only the first few of them, and
nothing waits for them. Pulling down on a tab of Favourites itself still goes Now. So does a tap on a heart.

## Amendment (2027-01-02): a read that a change of the network cut off
What was sent over a network that is gone gets no answer, and nothing says so until the 30 s timeout. Then the page said
"You're offline" although the next network had long been there.
- **A query is sent again** when it has no answer 2 s after the network changed, or when it failed across the change. The
  old network often still delivers an answer in those 2 s. Changes less than 2 s apart count as one.
- **A failure waits up to 1 s for a change** while the system still believes there is a network. Android closes the
  connections of a Wi-Fi about 30 ms before it tells that mobile data took over. Without a network, and after a timeout,
  the caller hears of the failure at once.
- **Once for each change,** not once in all: after airplane mode, mobile data is there a few seconds before the Wi-Fi.
- **It costs its budget again** and goes before the others in its lane, as after a 429.
- **A mutation is never sent again that way.** AniList may have done what it asks. The Outbox has its own rules
  (ADR-0066).
- **The AnimeThemes client does the same** (ADR-0079), but it has no lanes, so there the query goes to the end of the line.
- **A shorter timeout** was weighed: it would fail slow answers on a bad connection, and still show a failure.
