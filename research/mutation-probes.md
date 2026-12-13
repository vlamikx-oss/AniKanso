# Signed-in AniList mutation probes

For the wayfinder ticket "Verify AniList mutation behaviour with a token". Run on 2026-12-13 against
`graphql.anilist.co` with the owner's token from the desktop client (`59840`, the PIN page), on:
- a throwaway Library entry for Try Knights (media `108444`, finished TV, 12 episodes);
- three throwaway studio favourites (bones `4`, ufotable `43`, Studio Ghibli `21`; the Viewer had none);
- the Viewer's title and staff-name languages.

Everything was undone at the end: the entry deleted, the favourites removed, the settings restored and the 7 list
activities the probes posted deleted. The token was then revoked on AniList and its file deleted.

Sources: [`mutation-probes/log.md`](mutation-probes/log.md) (every request and response, the token, the Viewer's id
and name redacted; [`log-revoked.md`](mutation-probes/log-revoked.md) for the revoked token),
[`mutation-probes/facts.json`](mutation-probes/facts.json) and the script
[`mutation-probes/probe.py`](mutation-probes/probe.py). "#n" below is the log entry.

## Saving a Library entry

- **Omitted arguments are left unchanged**, both ways an omission can be sent (#9, #10):
  - absent from the document;
  - declared and passed in the document but absent from the variables map, which is what Apollo Kotlin sends for
    `Optional.Absent`.
- **An explicit null clears a date** (#11): `completedAt: null` in the variables came back as
  `{year: null, month: null, day: null}`, with `startedAt` untouched.
- **A save by `mediaId` with no `id` is an upsert:**
  - with no entry, it creates one (#6);
  - with an entry, it updates that same entry (same `id`), leaving the fields it doesn't carry (#12).
- **`score` and `scoreRaw` together: `score` wins**, in either argument order (#24, #25). `score: 3` beside
  `scoreRaw: 80` stored 30/100 under the Viewer's `POINT_10_DECIMAL`. `scoreRaw` alone stores as sent (#8: 70 → `score`
  7).

## What AniList rewrites

| Save | What AniList also changed | # |
|---|---|---|
| PLANNING → CURRENT | nothing: `startedAt` is **not** filled | 7 |
| CURRENT, progress set to the total | status → COMPLETED, `completedAt` → today | 13 |
| CURRENT → COMPLETED, no `completedAt` | progress → the total, `completedAt` → today | 15 |
| COMPLETED → REPEATING, progress 1 | nothing (`completedAt` and `repeat` kept) | 16, 18 |
| REPEATING → COMPLETED | progress → the total, `repeat` + 1 | 17 |
| REPEATING, progress set to the total | status → COMPLETED, `repeat` + 1 | 19 |

"Today" was the Viewer's date (2026-12-13). Not probed: whether COMPLETED overwrites a `completedAt` that is already
set (in #17 it was already today).

## Failures

- **A save or delete by an id deleted elsewhere:** HTTP 400, `{"message": "validation", "status": 400,
  "validation": {"id": ["The selected id is invalid."]}}` (#30, #31). A first delete answers `{"deleted": true}` (#29).
  - Deleting an entry leaves its list activities in place.
- **Aliased saves beside a failing one:**
  - The whole response is HTTP 400, with every alias `null` in `data` and only the failing alias's error.
  - The good save **commits** even so: with the failing alias first, the good one's notes were stored (#27, #28).
  - Not separately verified: the good-first order (#26), whose notes the next probe overwrote. It ran before the
    failure.
- **An explicit null on a query filter** (`createdAt_greater: null`) is refused with HTTP 400 "Illegal operator and
  value combination." (#20, #23). Unset filters must be left out (Apollo's `Optional.Absent`), never sent as null.

## A save that changes nothing

- Progress set to its current value (#21), and a save carrying only the `id` (#22), left `updatedAt` as it was.
- Neither posted list activity: none of the 7 activities found at the end (#51) was created at or after the no-op
  saves, and none was changed by them.
- Side fact: with the Viewer's `activityMergeTime` of 720 minutes, the progress saves of #8–#12 left no activity of
  their own by the end. Status changes each left one: plans to watch, completed, rewatched, watched/rewatched episode.

## Favourites

- **`ToggleFavourite` with the kind's connection selected returns the state after the toggle** (#33–#35, #39).
- **A second toggle reverts the first** (#39).
- **A new favourite lands last.** Each new one got `favouriteOrder` 2000, and ties keep the order they were added in
  (#33–#35).
- **`UpdateFavouriteOrder` with a whole kind's ids and orders 0..n-1 stores exactly that order** (#36).
- **Ids it isn't sent keep their old `favouriteOrder`.** Sending only two of three gave the third a tie with one of them
  (#37, #38). Always send the whole kind.

## The token and the session

- **The token is a JWT.**
  - Header: `typ` JWT, `alg` RS256, plus a `jti`.
  - Claims: `aud` (the client id as a string of digits: `59840` here), `jti` (80-character string), `iat`, `nbf` and
    `exp` (Unix seconds), `sub` (the Viewer's id as a string of digits, equal to `Viewer.id`), `scopes` (empty list).
  - `exp` − `iat` is exactly 365 days.
- **`state` is echoed.** An authorize URL with `&state=probe` came back with `state=probe` in the redirect's fragment.
  Seen by the owner on the PIN page (desktop client); the Android client's `anikanso://auth` redirect goes through the
  same endpoint but wasn't seen.
- **A refused token** (revoked; [`log-revoked.md`](mutation-probes/log-revoked.md) #1, #4): HTTP **400**, `data: null`,
  `{"message": "Invalid token", "status": 400}`.
  - The same answer for a malformed token.
  - It fails **public** queries too: `Media(id: 1)` sent with the revoked token got the same 400. A request carrying a
    refused token gets nothing.
- **No token on a Viewer-only field:** HTTP **401**, `data: {"Viewer": null}`, `{"message": "Unauthorized.",
  "status": 401}`. It can't be confused with a refused token: the status, the message and `data` all differ.
- **Rate headers with a token** count each top-level field, as without one (#2–#4):
  - `X-RateLimit-Limit` 30;
  - a request with three aliased fields cost 3, a one-field request 1.

## Names and titles

Read for character `40` (Luffy: first Luffy, middle "D.", last Monkey, a native name), staff `96870` (Hayao Miyazaki,
Japanese, no middle) and staff `103009` (Joe J. Thomas, English, middle "J.", no native name).

| Viewer's `staffNameLanguage` | Luffy | Miyazaki | Joe J. Thomas | # |
|---|---|---|---|---|
| ROMAJI_WESTERN (`full`) | Luffy Monkey | Hayao Miyazaki | Joe Thomas | 40 |
| ROMAJI_WESTERN (`userPreferred`) | Luffy D. Monkey | Hayao Miyazaki | Joe J. Thomas | 40 |
| ROMAJI (`full`) | Monkey Luffy | Miyazaki Hayao | Thomas Joe | 42 |
| ROMAJI (`userPreferred`) | Monkey D. Luffy | Miyazaki Hayao | Joe J. Thomas | 42 |
| NATIVE (`userPreferred`) | モンキー・D・ルフィ | 宮崎駿 | Joe J. Thomas | 44 |

- `full` never carries the middle name, and follows the setting's order for everyone.
- `userPreferred` carries the middle name:
  - ROMAJI_WESTERN: first middle last;
  - ROMAJI: last middle first, but only for Luffy and Miyazaki;
  - NATIVE: the native name, falling back to the Western order when there is none.
- Open: ROMAJI kept Joe J. Thomas in Western order either because he is English or because he has no native name. On
  AniList the two go together (Steve Blum, Crispin Freeman, Laura Bailey and Johnny Yong Bosch have no native name
  either), and every top-50 character has a native name.
- `middle` can be `""` as well as null (Steve Blum, staff `95012`).
- Most Western staff keep a middle name inside `first` ("Johnny Yong", "Mary Elizabeth", "J. Michael").
- **English title fallback** (#40, under the Viewer's own `titleLanguage` ENGLISH): media `107704` (no English title)
  gave `userPreferred` = its romaji "Kawaki wo Ameku"; `108444` gave its English title.
