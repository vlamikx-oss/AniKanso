# 0079. Theme songs from AnimeThemes.moe, by AniList id, with no MyAnimeList client

Status: accepted (2026-12-20)

## Context
Media details shows an anime's openings and endings, the Theme songs. AniList's API has no theme-song data.
AniHyou reads them from MyAnimeList's API, which needs a registered MyAnimeList client and the title's MyAnimeList
id. The owner doesn't want a MyAnimeList client.

Researched on 2026-12-20 from each service's own docs and live calls:
- **AnimeThemes.moe's GraphQL API** looks anime up directly by AniList id, many in one request, through
  `filterAnimeByExternalSite(site: ANILIST, id: [...])` at `rs.animethemes.moe/graphql`.
  - Each theme song comes with its type (OP, ED), sequence, romaji and native title, credited artists with their
    roles, episode ranges as free text, and a spoiler flag.
  - It needs no key, only `Content-Type` and `User-Agent` headers.
  - It allows 90 requests a minute and answers 429 with `Retry-After` beyond that.
  - Its old JSON:API is deprecated.
- **Its terms** forbid commercial or competing use without the moderators' approval. AniKanso is neither. No licence
  for the data, and no rule on caching, was found.
- **Its video and audio files** refused a request that didn't come from a browser, and nothing on the site permits
  embedding them.
- **Jikan**, an unofficial MyAnimeList API, is keyless but needs the MyAnimeList id, returns plain text only, and its
  terms page answers 404.

## Decision
- **AnimeThemes.moe, by AniList id.** Media details' "Openings and endings" part, for anime only, comes from one
  AnimeThemes query per title. AniKanso registers nothing and fetches no MyAnimeList id.
- **Its own client, beside AniList's.**
  - A second Apollo service in `core:network`, with AnimeThemes' schema committed and refreshed by hand, as AniList's
    is (ADR-0031).
  - A `User-Agent` naming AniKanso and its version.
  - Its own limiter, which stays under AnimeThemes' limit and waits out a 429's `Retry-After`.
  - AniList's throttle (ADR-0073) never sees these requests, and the token never goes there (ADR-0069).
- **Stored in Room with the Catalogue,** as Media details' `theme_songs` section.
  - It is kept 7 days and evicted with the title's other data (ADR-0065).
  - It loads with Media details' lazy sections. When it fails, the rest of the page is unaffected.
- **A link out, never playback.** A tap opens the Theme song's first video page on animethemes.moe in the browser,
  because a bare `OP1` page answers 404. With no video, it opens the anime's page. The app plays and embeds nothing.
- **Checked and refused like AniList.**
  - The weekly `watch` job checks the AnimeThemes operation against its live schema (ADR-0078), reporting
    `[AF-RELEASE-08]`.
  - The Offline sample refuses AnimeThemes requests as it refuses AniList's (`[AF-NET-02]`, ADR-0070).

## Considered options
- **MyAnimeList's API,** as AniHyou does: a client to register, and the MyAnimeList id to fetch, for one part of one
  screen.
- **Jikan:** it needs the MyAnimeList id, returns text the app would have to parse, and has no reachable terms.
- **AnisongDB:** it has no episode ranges, and its terms weren't checked.
- **Playing the theme songs in the app:** the files refuse non-browser requests, and nothing permits it.
- **No theme songs in v1.**

## Consequences
- **ADR-0018 amended:** a third service receives requests (below that ADR's 2026-12-19 amendment).
- **`PRIVACY.md` and About name AnimeThemes.moe.** It learns which anime's details a person opens, by AniList id, and
  nothing else.
- **The owner reads AnimeThemes' terms** together with AniList's, before the AnimeThemes client is built.
- **A second schema** to refresh by hand, and a second rate limit to respect.
- **If AnimeThemes goes away or changes its terms,** only the "Openings and endings" part goes, with this client.
- **Out of scope still:** the music streaming sheet and playback.

## Amendment (2026-12-30): where the API is, and the address of a page

- **The API moved.** `rs.animethemes.moe/graphql` answers 308 to `graphql.animethemes.moe`, which the app asks directly.
- **A page's name has the version, and only the tags that exist.** It is the slug, `v2` and up for a later version, and
  the video's tags after a dash if it has some: `OP1-BD`, `OP1v2`, `OP2`. Many videos have no tags, and a name that ends
  in a dash answers 404.
