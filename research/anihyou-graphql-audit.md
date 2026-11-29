# AniHyou GraphQL audit

Research for the ticket "AniHyou GraphQL audit" (AniKanso v1 wayfinding, issue 04). This is input for the data-ownership
decision and the Feature module map.

**Licence note (ADR-0064).** None of AniHyou's GraphQL text appears here. Operations are described by their AniList root
field, the arguments and the fields they need, so they can be written fresh against AniList's schema. The proposed
fragment names (`EntryFields`, `MediaCard` and so on) are new names, not AniHyou's.

**Sources.** AniHyou-android at commit `c532c269` (2026-11-01). Paths below are relative to that repository:
operations in `core/network/src/main/graphql/operations/`, call sites in `core/network/.../api/*Api.kt`,
`core/domain/.../repository/*Repository.kt` and `feature/*/...ViewModel.kt`. The AniList schema used for argument
names is AniHyou's checked-in copy, `core/network/src/main/graphql/schema.graphqls`.

**How requests are counted.** AniHyou's Apollo client has a 10 MB **memory-only** normalized cache
(`core/network/.../NetworkModule.kt`), and most queries use `CacheFirst` unless the user refreshes. The counts below are
for a **cold visit**, meaning the first visit after the process starts. A warm revisit in the same process may be
served from memory. "Paging" means one more request per page of 25 (AniHyou's default `perPage`, set in each
repository).

---

## 1. Summary

| Screen (v1) | AniHyou requests per cold visit | Proposed (v1) | Main saving |
|---|---|---|---|
| Home (continue + airs today) | 5 (2 list pages, 2 seasonal "planning" pages, unread count) | 1 (today's airing schedule + unread count, aliased); 0 for continue | Continue is read from the Room library; the badge shares the request |
| Library (anime or manga tab) | 1 full `MediaListCollection` per type, per visit | 0 on visit; sync is 1 request for both types (aliased), or a delta page | Room is the source; one sync instead of a fetch per tab |
| Edit-entry sheet | 0 to open, +1 to load custom lists, 1 to save, +1 to save custom lists | 0 to open, 1 to save (custom lists in the same mutation); the outbox flushes N edits in 1 request | Custom lists come with the entry; the outbox uses aliased mutations |
| Discover home (anime) | up to 6 (one per section, lazily) | 1 (all sections aliased) | Aliases |
| Discover home (manga) | up to 4 | 1 (or 0 more if fetched with anime) | Aliases |
| Search | 1 per submit + paging; +1 genre/tag collection when filters open | Same; genre/tag collection cached for days in Room | Card fields cut by about 60% |
| Seasonal chart, Charts | 1 per page | 1 per page | Card fields cut, no full list entry |
| Media details (v1 sections) | 5 (details, characters & staff, relations & recommendations, stats, following) + 1 MAL call | 2 (above-the-fold, then one batched request for all lazy rows) | Batch the lazy rows; drop 50+50 cast/staff with every VA language |
| "See all" characters | 1 per page (page 1 fetched again) | 1 per page (starts at page 2 if the row already has page 1) | |
| Character page | 1 + 1 when the Media tab opens + paging | 1 (details + first media page) + paging | |
| Staff page | 3 on open (details + media page + characters page, whichever tab is shown) | 1 (details + first page of the visible tab) + 1 when the other tab opens | Lazy tabs |
| Studio page | 1, or **2** when the studio has more than 25 media (page 1 is fetched twice) | 1 | Fixes a duplicate fetch |
| User stats (anime) | up to **16** (overview + 5 lists × 3 sorts) | 1 | Sort on the client; one query per media type |
| User stats (manga) | up to **10** (overview + 3 lists × 3 sorts) | 1 (or 0 if aliased with anime) | Same |
| Favourites | 1 per tab (5 tabs) + paging; the reorder screen fetches again | 1 (five first pages aliased) + paging | Aliases; reorder reads the same data |
| Notifications inbox | 2 (unread count + first page) + paging | 1 (page + count aliased) + paging | |
| Background notification check | 2 per run (count, then a page sized by the unread count) | 1 per run, inside the sync job | Same worker as library sync |
| Login / viewer / profile / settings | 1 at login, 1 per profile visit, 1 per settings visit (3 overlapping Viewer queries) | 1 Viewer query at login and on sync | One `ViewerFields` fragment |

The biggest savings, in order:

1. **Home stops querying lists.** AniHyou fetches the watching and reading lists again on every Home visit, plus two
   "planning this season / next season" pages. v1 already syncs the whole library into Room, so Continue costs no
   request at all.
2. **Stats become one request per media type.** AniHyou fetches every stats tab separately and fetches it again for
   each sort (count, mean score, time). That is up to 26 requests for anime and manga.
3. **Media details goes from 5 requests to 2.** The heavy part was 50 characters with every voice actor in every
   language, plus 50 staff. A row needs about 10 of each.
4. **Media cards stop carrying the full list entry.** Every Discover card, relation and character/staff/studio media
   item fetches about 15 entry fields (notes, dates, advanced scores and so on) only so a long-press can open the edit
   sheet. v1 reads the entry from Room by `mediaId`.
5. **Discover and favourites batch with aliases.** Discover: 6 + 4 → 1 or 2. Favourites: 5 → 1.

---

## 2. Fragments and operations AniHyou shares

These selections are reused across screens. The over-fetching listed per screen mostly comes from them.

- **Media basics** (`mediadetails/MediaDetails.graphql`, a fragment defined there): `id`, `title.userPreferred`,
  `format`, `duration`, `episodes`, `chapters`, `volumes`, `type`, `isAdult`. Most cards show only the title, cover,
  `isAdult` and sometimes `format`. `duration`, `chapters` and `volumes` are mostly unused.
- **Basic list entry** (`medialist/MediaListCollection.graphql`): `id`, `mediaId` (through the store key), `status`,
  `score`, `advancedScores`, `progress`, `progressVolumes`, `repeat`, `private`, `hiddenFromStatusLists`, `updatedAt`,
  `createdAt`, `priority`, `startedAt{y,m,d}`, `completedAt{y,m,d}`, `notes`. It is nested in **every** media card
  query (explore, search, chart, relations, recommendations, character, staff and studio media). The cards show only
  `status` (`feature/explore/.../DiscoverMediaContent.kt`, `charts/MediaChartListView.kt`,
  `mediadetails/.../MediaRelationsView.kt`, `characterdetails/.../CharacterMediaView.kt`,
  `staffdetails/.../StaffMediaView.kt`). The rest is there so the long-press edit sheet can open without a fetch.
- **Common list entry**: the basic entry plus media `coverImage{large,color}`, `nextAiringEpisode{episode,
  timeUntilAiring,airingAt}`, `status`, `title{romaji,english,native}`, `synonyms`, `format`, `countryOfOrigin`,
  `startDate.year`, `genres`, `tags{name,rank}`. Used by Library and Home.
- **Explore media**: media basics plus `status`, `coverImage{large,color}`, `popularity`, `bannerImage`,
  `weightedScore`, `nextAiringEpisode{…}`, `genres`, and the full basic entry. Explore cards show only the title, cover,
  `weightedScore`, entry `status` and (on the airing row) `nextAiringEpisode`. `popularity`, `bannerImage` and
  `coverImage.color` are used only by the calendar and the widget, both out of scope
  (`grep` for each field across `feature/`). `genres` is shown only on the seasonal chart.
- **Page info**: `currentPage`, `hasNextPage`. Fine.
- **Voice actor**: `id`, `name.userPreferred`, `image.medium`, `languageV2`, fetched with no language filter.

Dead code: `BasicMediaDetailsQuery` and `MediaListIdsQuery` have no callers in `app/` or `feature/`
(`grep getBasicMediaDetails|getMediaListIds`).

---

## 3. Per screen

### 3.1 Home (v1: continue + airs today)

**AniHyou** (`feature/home/.../current/CurrentViewModel.kt`, `HomeViewModel.kt`): the "Current" tab runs three flows at
once on init, plus the unread badge.

| # | Operation | Root and arguments | Notes |
|---|---|---|---|
| 1 | user media list (anime) | `Page.mediaList(userId, type: ANIME, status_in: [CURRENT, REPEATING], sort: UPDATED_TIME_DESC)`, plus an aliased `score(format:)` | `page` and `perPage` are left out, so you get **only the server's default first page**. Longer watching lists are cut silently. |
| 2 | user media list (manga) | same, `type: MANGA`, page 1 of 25 | Only 25 entries are ever shown. |
| 3 | my seasonal (current season) | `Page.media(season, seasonYear, onList: true, sort: [START_DATE, POPULARITY_DESC])` → `mediaListEntry{common entry}` | Filtered on the client to `PLANNING`. |
| 4 | my seasonal (next season) | same, next season | Merged with #3 on the client. |
| 5 | unread count | `Viewer.unreadNotificationCount` | `NetworkOnly`, watched: a network call on every Home visit. |

Five requests per cold visit, and five again on pull-to-refresh. #1–#4 all fetch the **common list entry**, the same
data Library already fetches. AniHyou has no "airs today" section. The closest is Discover's airing row (see 3.4).

Fields fetched and never shown on Home: `synonyms`, `tags`, `genres`, `countryOfOrigin`, `startDate`,
`title.romaji/english/native` (used only by Library's search), `createdAt`, `advancedScores`, `notes`,
`hiddenFromStatusLists`, `private`, `coverImage.color`.

The aliased score fix (`scoreFixed`) works around AniList sometimes returning the score in another format
(`MediaListRepository.getUserMediaList`, the comment in the source). v1 should always ask for the score with an
explicit `format:` argument.

**Proposed for v1**

- **Continue**: no request. Read the CURRENT and REPEATING entries from the Room library. It is filled by library
  sync (3.2), with media `nextAiringEpisode` stored alongside each entry.
- **Airs today**: `nextAiringEpisode` only knows the *next* episode. An episode that aired earlier today has already
  moved on, so this needs a small query:
  - `Page(perPage: 50).airingSchedules(mediaId_in: [ids of RELEASING media on the user's lists, from Room],
    airingAt_greater: startOfLocalDay, airingAt_lesser: endOfLocalDay, sort: TIME)` → `id`, `episode`, `airingAt`,
    `mediaId`. Title and cover come from Room.
  - For guests (no list), the same root without `mediaId_in`, with `media{MediaCard}` added.
- **Badge**: alias `Viewer{unreadNotificationCount}` into the same document, so Home costs **1 request**, or 0 when the
  data is fresher than the freshness window.
- Arguments named here exist in the schema: `airingSchedules(mediaId_in, airingAt_greater, airingAt_lesser, sort)`.

### 3.2 Library (anime/manga by status, custom lists)

**AniHyou** (`feature/usermedialist/.../UserMediaListViewModel.kt`):
`MediaListCollection(userId, type, sort)` with no `chunk`/`perChunk`, so the **whole list for one type comes in one
response**. Each group returns `name`, `isCustomList` and `entries{common list entry}`, plus `hasNextChunk`. That is 1
request per type tab per cold visit, and 1 per refresh. There is no paging loop.

Every field of the common entry is used *somewhere* in Library:

- the card uses title, cover, progress, episodes/chapters/volumes, `nextAiringEpisode`, `format`, `repeat`, `notes`
  (indicator) and `priority` (colour; priority colours are out of scope for v1)
- client-side search uses `title.romaji/english/native` and `synonyms` (`UserMediaListViewModel.kt:474-482`)
- client-side filters use `countryOfOrigin`, `startDate.year`, `genres` and `tags.name`
  (`UserMediaListViewModel.kt:380-403`)
- client-side sort uses `updatedAt` and `createdAt` (`core/model/.../MediaListSort.kt`)

Never shown in Library: `tags.rank`, `coverImage.color` (only calendar and widget use it), `advancedScores`, `private`,
`hiddenFromStatusLists`, `startedAt`/`completedAt` (edit sheet only).

Duplication: an entry on a custom list appears **once per group it belongs to**, with every field repeated, because
custom lists come back as extra groups. If `splitCompletedSectionByFormat` is on, the completed section is also split
into groups.

**Proposed for v1.** Library reads Room; the network only fills it (ADR-0007, ADR-0054).

- **Full sync** (on app open if stale, on pull-to-refresh, every 6 h): one document with two aliases, `anime:` and
  `manga:`, each a `MediaListCollection(userId, type, forceSingleCompletedList: true, perChunk: 500, chunk: n)`. Add
  `user{ViewerFields}` once (see 3.12) so viewer options travel with the sync. Each group: `name`, `isCustomList`,
  `status`, `entries{EntryFields, media{LibraryMedia}}`. Chunk the response; very large lists (thousands of entries)
  need more than one chunk.
- **Delta sync** (an idea to check against the API before adopting it): `Page.mediaList(userId, type, sort:
  UPDATED_TIME_DESC, perPage: 50)`, paging until an entry's `updatedAt` is ≤ the last sync time. Usually 1 request
  per type instead of the whole collection. Deletions don't show up this way, so a full sync must still run, for
  example daily or on pull-to-refresh.
- Custom lists: ask for `customLists(asArray: false)` on each entry, a JSON map of list name to boolean, and build the
  custom-list tabs locally. The custom groups can't be filtered out server-side. Entries with
  `hiddenFromStatusLists: true` exist only in custom groups, so keep the groups and deduplicate by entry `id` when
  writing to Room.
- **`EntryFields`** (shared with the edit sheet and the mutation responses): `id`, `mediaId`, `status`,
  `score(format: <user's format>)`, `progress`, `progressVolumes`, `repeat`, `priority`, `private`,
  `hiddenFromStatusLists`, `notes`, `startedAt{year month day}`, `completedAt{year month day}`, `updatedAt`,
  `createdAt`, `customLists(asArray: false)`, and `advancedScores` only if the user has advanced scoring on.
  The edit sheet reads every one of these from Room offline, so trimming them would break offline editing. `updatedAt`
  is also the last-write-wins key.
- **`LibraryMedia`**: `id`, `type`, `format`, `status`, `episodes`, `chapters`, `volumes`, `isAdult`,
  `title{userPreferred romaji english native}`, `coverImage{large color}` (the colour is the image placeholder in the
  performance budget), `nextAiringEpisode{episode airingAt}`, `startDate{year}`. Keep `airingAt` and derive the
  countdown on the client; `timeUntilAiring` goes stale in Room. **Decide when the Library filter scope is decided:**
  `synonyms`, `genres`, `tags{name}` and `countryOfOrigin` exist only for search and filters. `tags` is the heaviest
  field per entry; leave it out unless v1 filters by tag.

### 3.3 Edit-entry sheet

**AniHyou** (`feature/editmedia/.../EditMediaViewModel.kt`, `MediaListRepository.kt`):

- Open: 0 requests. The caller passes the entry in, which is why every card carries the full entry.
- Custom lists: `MediaList(id, userId).customLists` on demand. That is +1 request, and the comment in the source says
  `userId` is required or the result is null.
- Save: `SaveMediaListEntry(mediaId, status, score, progress, progressVolumes, startedAt, completedAt, repeat,
  private, hiddenFromStatusLists, notes, advancedScores, priority)` → basic entry. Custom lists are a **separate**
  `SaveMediaListEntry(mediaId, customLists)` → basic entry + `customLists`. `startedAt` and `completedAt` are always
  sent, even unchanged.
- Delete: `DeleteMediaListEntry(id)` → `deleted`.
- Score format and advanced-scoring settings come from preferences saved at login (no request).

**Proposed for v1**

- Open: 0 requests. Read the entry from Room by `mediaId`; no entry means "add to list".
- Save: one `SaveMediaListEntry` carrying the changed arguments, `customLists` included. Respond with `EntryFields`
  so Room is reconciled with the server's `updatedAt`.
- Outbox flush: put pending edits into **one mutation document with aliased `SaveMediaListEntry` fields** (`e1:`,
  `e2:` …), each returning `EntryFields`. N queued edits cost 1 request. `UpdateMediaListEntries` (bulk) applies the
  *same* values to many ids, so it doesn't fit differing edits.
- Delete: `DeleteMediaListEntry(id)` → `deleted`, queued like any other edit.

### 3.4 Discover: home sections, search, seasonal chart, charts

**AniHyou Discover home** (`feature/explore/.../anime/AnimeExploreViewModel.kt`, `manga/MangaExploreViewModel.kt`).
One request per section, fired as the section scrolls into view (`addNextInfo`), 25 items each:

- anime: airing (`Page.airingSchedules(airingAt_greater: now, sort: TIME)` → `media{explore media}`, filtered on the
  client), *or* airing on my list (`Page.media(type: ANIME, status: RELEASING, onList: true, sort: POPULARITY_DESC)`),
  this season (`Page.media(season, seasonYear, sort: POPULARITY_DESC, isAdult)`), trending (`sort: TRENDING_DESC`),
  next season, popular (`POPULARITY_DESC`), newly added (`ID_DESC`). Up to **6**.
- manga: trending, popular, popular manhwa (`countryOfOrigin: KR`), newly added. Up to **4**.

The on-list filter for the airing row runs over one page of 25 global schedules (`MediaRepository.getAiringAnimesPage`),
so on-list items past the first 25 are silently missed.

**Search** (`search/SearchViewModel.kt`): 1 request per submit (not per keystroke), paged by 25.
`Page.media(search, type, sort, genre_in, genre_not_in, tag_in, tag_not_in, minimumTagRank, format_in, status_in,
episodes/duration/chapters/volumes/weightedScore _lesser/_greater, startDate_greater, startDate_lesser, season, onList,
isLicensed, isAdult, countryOfOrigin, source_in)`. The filter sheet loads `GenreCollection` + `MediaTagCollection{id
name}` once per cold visit (`feature/genrestags`). AniHyou also searches characters, staff, studios and users. User
search is social and out of scope; the other three are optional for v1.

**Seasonal chart** (`season/SeasonAnimeViewModel.kt`): `Page.media(season, seasonYear, sort, isAdult)` → explore
media, 1 per page.

**Charts** (`charts/MediaChartViewModel.kt`): `Page.media(sort, type, status, format, countryOfOrigin, isAdult)` →
media basics + `format`, `startDate.year`, `status`, `coverImage.large`, `weightedScore`, `genres`, `episodes`,
`chapters`, `duration` and the full basic entry. 1 per page.

Fields fetched and never shown:

- Discover home rows show title, cover, `weightedScore`, entry status and, on the airing row only,
  `nextAiringEpisode`. Unused: `popularity`, `bannerImage`, `genres`, `nextAiringEpisode` (outside the airing row),
  `status`, `duration`/`chapters`/`volumes`, and 14 of the 15 entry fields.
- Search, seasonal chart and charts use the horizontal card (title, cover, format, episodes/chapters, duration, score,
  genres, status, year, entry status). Unused: the 14 extra entry fields, plus `popularity` and `bannerImage` on the
  seasonal chart.

**Proposed for v1**

- **`MediaCard`** (vertical card): `id`, `type`, `isAdult`, `title{userPreferred}`, `coverImage{large color}`,
  `averageScore` or `weightedScore` (one, used consistently), and `mediaListEntry{id status}`. The entry part is
  optional: for a logged-in user the status badge can be joined from Room by `mediaId`. Keep `{id status}` as a cheap
  fallback for entries synced after the page loaded. Guests skip it.
- **`MediaRowItem`** (horizontal card): `MediaCard` + `format`, `status`, `episodes`, `chapters`, `duration`,
  `startDate{year}`, `genres` (the first 3 shown).
- **Discover home**: **one** document per media type, with aliases over `Page(perPage: 15).media(...)`:
  `trending`, `thisSeason`, `nextSeason`, `popular`, `newest` (and `manhwa` for manga), each → `MediaCard`. Merge both
  types into a single document if both tabs sit on one screen. The airing row is Home's concern in v1; drop it here,
  or reuse the 3.1 query.
- **Search**: the same filter arguments → `MediaRowItem`, paged, 1 per submit. Store the genre and tag collection in
  Room with a long TTL (days), since it changes rarely: 0 requests per visit. Only `MediaTagCollection{name category
  isAdult}` is needed (`isAdult` to hide adult tags from guests and from users with adult content off; `category` to
  group the picker).
- **Seasonal chart / Charts**: `Page.media(…)` → `MediaRowItem`, 1 per page.

### 3.5 Media details (one page)

**AniHyou** (`feature/mediadetails/.../MediaDetailsViewModel.kt`, `MediaDetailsView.kt`). The tabs load lazily:

| Trigger | Operation | Root | Requests |
|---|---|---|---|
| open | media details | `Media(id)` → about 40 fields (below) | 1 |
| open (anime) | MAL / anime-themes REST call by `idMal` | outside AniList | +1 (music, out of scope) |
| Staff & characters tab | characters + staff | `Media(id){characters(page 1, perPage 50, sort [RELEVANCE, ROLE, FAVOURITES_DESC]){edges{id role node{id name.userPreferred image.medium} voiceActors(sort [RELEVANCE, LANGUAGE]){voice actor}}} staff(page 1, perPage 50, sort [RELEVANCE, ROLE]){edges{id role node{…}}}}` | 1 |
| Relations tab | relations + recommendations | `Media(id){relations{edges{id relationType(version 3) node{basics, coverImage.large, basic entry}}} recommendations(page 1, sort RATING_DESC){nodes{id rating userRating mediaRecommendation{…}}}}` | 1 |
| Stats tab | stats, then following | `Media(id){stats{statusDistribution{status amount} scoreDistribution{score amount}} rankings{id rank context type season year}}`, then a social "following" query | 2 |
| Reviews tab | threads, reviews, activity | out of scope | 3 |
| See all characters | `Media(id){characters(page, perPage)}` | | 1 per page, **starting again at page 1** |

That is 5 AniList requests for the parts v1 keeps, plus 1 MAL call.

Main query fields that v1 doesn't need:

- out-of-scope features: `externalLinks{…}` and `streamingEpisodes{…}` (media links), `idMal` (used only for the
  anime-themes music sheet)
- derivable: `siteUrl` (`https://anilist.co/{type}/{id}` builds the share link)
- duplicated: `mediaListEntry` selects `startedAt`/`completedAt` again on top of the entry fragment
- unused: `coverImage.large` *and* `extraLarge` are both fetched; only `extraLarge` is shown full-size, and `large` is
  the small poster
- `mediaListEntry` for the user card is redundant in v1 once Room holds the library

Characters & staff tab, never shown: 40 of the 50 characters and staff in a short row (the tab shows them all; v1's row
won't), and voice actors in every language (only the sheet lists them all). `languageV2` is used by that sheet.

Relations: the full entry is used only for its status. Recommendations are out of scope for v1.

**Proposed for v1.** Two requests, matching "sections load lazily":

1. **On open: `Media(id)`** → `id`, `type`, `format`, `status(version: 2)`, `isAdult`, `title{userPreferred romaji
   english native}`, `synonyms`, `coverImage{extraLarge large color}` (`large` for the shared-element poster,
   `extraLarge` for the hero), `bannerImage`, `description(asHtml: false)` (decide on HTML vs plain text once for the
   synopsis renderer), `startDate{year month day}`, `endDate{…}`, `season`, `seasonYear`, `episodes`, `duration`,
   `chapters`, `volumes`, `source(version: 3)`, `countryOfOrigin`, `averageScore`, `meanScore`, `popularity`,
   `favourites`, `isFavourite`, `genres`, `tags{id name rank isMediaSpoiler description}` (descriptions could be
   loaded on tap instead), `studios{edges{isMain node{id name isAnimationStudio}}}`,
   `nextAiringEpisode{episode airingAt}`, `trailer{id site thumbnail}` (only if the trailer stays in v1).
   The user's entry card reads Room. For a guest or a media not on the list, nothing extra is needed.
2. **When the first lazy row nears the viewport: one batched `Media(id)`** selecting
   - `characters(page: 1, perPage: 10, sort: [ROLE, RELEVANCE, ID])` → `pageInfo{hasNextPage}`, `edges{role
     node{id name{userPreferred} image{medium}} voiceActors(language: <preferred, default JAPANESE>, sort:
     [RELEVANCE]){id name{userPreferred} image{medium}}}`
   - `staff(page: 1, perPage: 10, sort: [RELEVANCE, ROLE])` → `pageInfo{hasNextPage}`, `edges{role node{id
     name{userPreferred} image{medium}}}`
   - `relations{edges{relationType(version: 2 or 3) node{MediaCard minus score}}}`
   - `stats{statusDistribution{status amount} scoreDistribution{score amount}}`, `rankings{id rank type context
     season year allTime}`

   Three tab requests become one. The rows are small once trimmed (about 10 + 10 + about 10 relations).
3. **See all characters / staff**: `Media(id){characters(page, perPage: 25, …)}` with the same edge fields, plus
   `voiceActorRoles` or all-language VAs only if the full list shows them. Start at **page 2** when the row already
   holds page 1 at the same page size (or use one size for both). The staff full list is the same with `staff(…)`.
   AniHyou has no paged staff list (50 maximum).

If the stats and rankings section is rarely opened, split it into a third request. Measure first.

### 3.6 Character page (tabs)

**AniHyou** (`feature/characterdetails/.../CharacterDetailsViewModel.kt`):

- On open: `Character(id)` → `id`, `name{userPreferred native alternative alternativeSpoiler}`, `image{large}`,
  `description`, `gender`, `dateOfBirth{…}`, `age`, `bloodType`, `favourites`, `isFavourite`, `siteUrl`. 1 request.
- Media tab, the first time it is shown (page 0 → `onLoadMore`):
  `Character(id){media(page, perPage 25, sort POPULARITY_DESC){edges{id node{basics, coverImage.large, basic entry}
  characterRole voiceActors(sort [RELEVANCE, LANGUAGE]){voice actor}} pageInfo}}`. +1, then paging.

Never shown: `name.alternative` and `alternativeSpoiler` (`CharacterInfoView.kt` shows only `userPreferred` and
`native`), `siteUrl` (derivable), the 14 extra entry fields. Voice actors in every language are used only by the VA
sheet.

**Proposed**: one `Character(id)` with `id`, `name{userPreferred native alternative}` (show alternatives, or drop
them), `image{large}`, `description(asHtml: false)`, `gender`, `dateOfBirth{year month day}`, `age`, `bloodType`,
`favourites`, `isFavourite`, plus `media(page: 1, perPage: 25, sort: POPULARITY_DESC){pageInfo{hasNextPage}
edges{characterRole node{MediaCard minus score} voiceActors(language: <preferred>){id name{userPreferred}
image{medium}}}}` aliased into the same request. That is 1 on open; the first media page is ready when the tab opens.
Further pages fetch only the `media(...)` field.

### 3.7 Staff page (tabs)

**AniHyou** (`feature/staffdetails/.../StaffDetailsViewModel.kt`): the details query and **both** paged flows start
in `init`. `pageMedia` and `pageCharacters` start at 0, and the `filter { hasNextPage… }` lets the first emission
through, so **3 requests run on open**, whichever tab is visible:

- `Staff(id)` → `name{userPreferred native alternative}`, `image{large}`, `description`, `primaryOccupations`,
  `gender`, `dateOfBirth`, `dateOfDeath`, `age`, `yearsActive`, `homeTown`, `bloodType`, `favourites`,
  `isFavourite`, `siteUrl`
- `Staff(id){staffMedia(page, perPage 25, sort START_DATE_DESC, onList, type){edges{id node{basics coverImage.large
  basic entry} staffRole} pageInfo}}`
- `Staff(id){characterMedia(page, perPage 25, sort START_DATE_DESC, onList){edges{id node{id title.userPreferred}
  characters{id image.large name.userPreferred}} pageInfo}}`

The first page is requested as **page 0**. The next scroll asks for page 1. If AniList clamps page 0 to 1 (not
verified), the first page is fetched twice. Never shown: `siteUrl`, the 14 extra entry fields.

**Proposed**: on open, `Staff(id)` with the details fields (drop `siteUrl`), plus the **visible tab's** first page
aliased in. Open on Info → include `staffMedia` page 1 (it is the likely next tab), or nothing. The other tab costs 1
request the first time it is shown. `staffMedia` edges: `staffRole`, `node{MediaCard minus score}`.
`characterMedia` edges: `node{id title{userPreferred} coverImage{large}}`, `characters{id name{userPreferred}
image{medium}}` (`medium` is enough for the grid; AniHyou fetches `large`). Pages start at 1.

### 3.8 Studio page

**AniHyou** (`feature/studiodetails/.../StudioDetailsViewModel.kt`): `Studio(id)` → `id`, `name`, `favourites`,
`isFavourite` and `media(isMain: true, page: 1, perPage: 25, sort: START_DATE_DESC){nodes{id coverImage.large isAdult
title.userPreferred startDate.year mediaListEntry{id status}} pageInfo}`. The source has a comment saying this avoids
a second call. But when the details arrive with `hasNextPage == true`, the paging flow's first emission passes the
filter at `page = 1` and fetches `StudioMedia` page 1 **again** (then clears and re-adds). That is **2 requests** for
any studio with more than 25 media. This studio query is the leanest in AniHyou; its fields match the UI.

**Proposed**: the same shape. `Studio(id)` → `id`, `name`, `favourites`, `isFavourite`, `media(isMain: true, page: 1,
perPage: 25, sort: [START_DATE_DESC], onList)` → `pageInfo{hasNextPage}`, `nodes{MediaCard minus score, startDate{year}}`.
1 on open. The paging flow starts at page 2. Sort and on-list changes fetch only `media(...)`.

### 3.9 Detailed user stats

**AniHyou** (`feature/profile/.../stats/UserStatsViewModel.kt`, `UserRepository.kt`): one query per (tab × media
type × sort). Every sort chip (titles, mean score, time) is a new request with `sort:` passed to the server.

- Overview: `User(id){mediaListOptions{scoreFormat} statistics{anime|manga{count, episodesWatched|chaptersRead,
  minutesWatched|volumesRead, meanScore, standardDeviation, scores(sort MEAN_SCORE){…}, lengths{…}, formats{…},
  statuses{…}, countries{…}, releaseYears{…}, startYears{…}}}}`, with each distribution carrying `count`,
  `minutesWatched|chaptersRead` and `meanScore`
- Genres, tags, staff: `statistics{anime|manga{genres|tags|staff(sort){…, count, meanScore, minutesWatched,
  chaptersRead}}}`
- Voice actors, studios: anime only

Anime: 1 + 5 lists × 3 sorts = **up to 16**. Manga: 1 + 3 × 3 = **up to 10**.

Never shown: `chaptersRead` on anime lists and `minutesWatched` on manga lists (the fragment selects both for both
types); `meanScore` on the status, format and country distributions (they plot `count` and show hours,
`core/model/.../AnimeOverview.kt:140-184`). `mediaListOptions.scoreFormat` duplicates what is saved at login.

**Proposed**: **one `User(id){statistics{anime{…}}}` per media type**, or both aliased in one document when the screen
opens. It selects the overview block and all list blocks (`genres`, `tags{tag{id name}}`, `staff{staff{id
name{userPreferred} image{medium}}}`, `voiceActors{voiceActor{…}}`, `studios{studio{id name}}`), each with `count`,
`meanScore` and `minutesWatched` (anime) or `chaptersRead` (manga), and **no `sort`**. Sort on the client. Use `limit`
only if payloads prove large.

**Check before adopting:** does an unsorted, unlimited stats list return every item? The schema has `limit` and `sort`
on each list (`schema.graphqls:3015-3037`), and AniHyou always passes `sort` and never `limit`, so this audit can't
confirm the defaults. If the server caps an unsorted list, ask for the three sorts as three aliases of the same list
in the same request. That is still 1 request.

Stats for another user are out of scope (social), so `userId` is always the viewer. Cache in Room per sync, so a visit
inside the freshness window costs 0.

### 3.10 Favourites (view, toggle, reorder)

**AniHyou** (`feature/profile/.../favorites/UserFavoritesViewModel.kt`, `reorder/ReorderFavoritesViewModel.kt`,
`FavoriteApi.kt`):

- view: one `User(id){favourites{anime|manga|characters|staff|studios(page, perPage 25){edges{id favouriteOrder
  node{…}} pageInfo}}}` per tab visited, paged. Up to 5 on first visits.
- reorder: the reorder screen fetches the same five connections again (1 per type)
- toggle: `ToggleFavourite(animeId|mangaId|characterId|staffId|studioId)` → a throw-away selection
  (`anime{pageInfo{currentPage}}`)
- save order: `UpdateFavouriteOrder(<type>Ids, <type>Order)` → `anime{pageInfo{total}}`

The node fields are lean and all shown: media `title.userPreferred`, `coverImage.large`, `isAdult`; character/staff
`name.userPreferred`, `image.large`; studio `name`.

**Proposed**

- view: one `User(id){favourites{…}}` with all five connections aliased in one document, each `(page: 1, perPage:
  25)` (the schema caps favourites at 25) → `pageInfo{hasNextPage}`, `edges{favouriteOrder node{…}}`. Store them in
  Room. More pages fetch one connection at a time.
- reorder: reads Room, so 0 requests to open. Save is one `UpdateFavouriteOrder` with only the reordered type. The
  response selection can stay minimal; Room already holds the new order optimistically.
- toggle: `ToggleFavourite(<one id>)` with a minimal selection, and `isFavourite` flipped locally on the media,
  character, staff or studio row. A queued (outbox) toggle fits the offline-first model.

### 3.11 Notifications inbox (minus social) and airing notifications

**AniHyou inbox** (`feature/notifications/.../NotificationsViewModel.kt`, `NotificationRepository.kt`):

- 1 × `Viewer.unreadNotificationCount` when the screen opens without a count, to mark the first N as unread on the
  client
- `Page(page, perPage 25).notifications(type_in: <group>, resetNotificationCount: true on the first page)` with
  inline fragments for **24 notification types** (airing; following; 7 activity types; 5 thread types; related
  addition, data change, merge, deletion; 3 submission updates). Each media type selects both `coverImage.medium` and
  `.large` (`large` is used only by the system notification's big picture).
- Paging: 1 per page.

**AniHyou worker** (`feature/worker/.../NotificationWorker.kt`): every run does `unreadNotificationCount` (NetworkOnly).
If the count is greater than 0, it fetches `notifications(page 1, perPage: unreadCount)` with **no type filter**. The
schema caps `perPage` at 50, so more than 50 unread are truncated. Airing notifications are AniList's own
`AiringNotification` entries, filtered on the device by per-media allowances in Room.

**Proposed for v1**

- **Kept types**: `AIRING`, `RELATED_MEDIA_ADDITION`, `MEDIA_DATA_CHANGE`, `MEDIA_MERGE`, `MEDIA_DELETION`, and maybe
  `MEDIA_SUBMISSION_UPDATE`. Everything activity-, follow- or thread-related is social or forum and out of scope.
- **Inbox**: one document: `Viewer{unreadNotificationCount}` + `Page(page: 1, perPage: 25){pageInfo{hasNextPage}
  notifications(type_in: [kept types], resetNotificationCount: true){…}}`. 1 request on open, 1 per further page.
  Inline fragments, kept types only:
  - airing → `id type createdAt episode contexts media{id type isAdult title{userPreferred} coverImage{medium}}`
  - related addition → `id type createdAt context media{…same}`
  - data change and merge → `id type createdAt context reason media{…same}` (+ `deletedMediaTitles` for merge if
    shown)
  - deletion → `id type createdAt context reason deletedMediaTitle`
- **Caveats for the spec**:
  - `unreadNotificationCount` counts **all** types, social included, so the badge can show unread items the inbox
    hides. Either label it as AniList's count or count kept-type unreads on the client.
  - `resetNotificationCount: true` clears every type, social included. Accept it and document it.
- **Worker** (same job as library sync, per the map): add the inbox query (page 1, `perPage: 25`, kept types, **no
  reset**) to the sync document, plus `Viewer{unreadNotificationCount}`. Filter new items by `createdAt` > the last
  seen value stored locally, as AniHyou does, since AniList has no `createdAt` filter. `coverImage{large}` is needed
  only for the big-picture style: request it here, not in the inbox. Short-circuiting on a zero count saves payload,
  not requests, once everything is in one document.

### 3.12 Login and viewer

**AniHyou**:

- After the token arrives: `Viewer{id options{profileColor titleLanguage displayAdultContent}
  mediaListOptions{scoreFormat animeList{advancedScoringEnabled sectionOrder customLists} mangaList{sectionOrder
  customLists}}}`, saved to preferences (`LoginRepository.refreshUserIdAndOptions`). 1 request.
- Profile: `Viewer{id name avatar.large bannerImage about(asHtml) options{profileColor titleLanguage}
  mediaListOptions{…} isFollowing isFollower siteUrl donatorBadge donatorTier}`. 1 per profile visit.
- Settings: `Viewer{id options{displayAdultContent staffNameLanguage titleLanguage airingNotifications}
  mediaListOptions{scoreFormat animeList{advancedScoringEnabled advancedScoring customLists} mangaList{…}}}`. 1 per
  settings visit, and `UpdateUser(…)` returns the same selection.

These are three overlapping Viewer selections. `isFollowing`, `isFollower`, `donatorBadge` and `donatorTier` are social
or decorative, and `siteUrl` can be derived.

**Proposed**: one **`ViewerFields`** fragment: `id`, `name`, `avatar{large}`, `bannerImage`,
`options{titleLanguage staffNameLanguage displayAdultContent airingNotifications profileColor}`,
`mediaListOptions{scoreFormat rowOrder animeList{sectionOrder customLists advancedScoringEnabled advancedScoring}
mangaList{sectionOrder customLists advancedScoringEnabled advancedScoring}}`. Add `about` only if the profile shows a
bio. It is fetched at login and on every sync (through `MediaListCollection.user` or a sibling `Viewer` alias) and
stored in Room or DataStore. Profile and Settings read it locally: 0 requests. `UpdateUser(…)` returns
`ViewerFields`.

---

## 4. Proposed operation set (v1)

The fragment and operation names are proposals. Each would be written fresh in the owning `data` Layer (the schema
stays in `core/network`).

| Fragment | Fields |
|---|---|
| `EntryFields` | see 3.2 |
| `LibraryMedia` | see 3.2 (filter fields pending) |
| `MediaCard` | `id type isAdult title{userPreferred} coverImage{large color} averageScore`; optional `mediaListEntry{id status}` |
| `MediaRowItem` | `MediaCard` + `format status episodes chapters duration startDate{year} genres` |
| `PersonCard` | `id name{userPreferred} image{medium}` (characters, staff, voice actors) |
| `ViewerFields` | see 3.12 |
| `PageFlags` | `hasNextPage` (`currentPage` only if the paging source needs it) |

| Operation | Kind | Screen(s) | Root fields (aliased where several) |
|---|---|---|---|
| `LibrarySync` | query | Library, Home, edit sheet, worker | `anime: MediaListCollection`, `manga: MediaListCollection` (chunked), `Viewer{ViewerFields unreadNotificationCount}`, optional `Page.notifications` (kept types) |
| `LibraryDelta` | query | sync (if verified) | `Page.mediaList(sort: UPDATED_TIME_DESC)` per type |
| `HomeToday` | query | Home | `Page.airingSchedules(mediaId_in, airingAt range)`, `Viewer{unreadNotificationCount}` |
| `SaveEntries` | mutation | edit sheet, +1 buttons, outbox | N × aliased `SaveMediaListEntry` → `EntryFields` |
| `DeleteEntry` | mutation | edit sheet | `DeleteMediaListEntry` |
| `DiscoverHome` | query | Discover | 5–6 aliased `Page.media` → `MediaCard` |
| `SearchMedia` | query | Search | `Page.media(filters)` → `MediaRowItem` |
| `GenresAndTags` | query | Search filters | `GenreCollection`, `MediaTagCollection{name category isAdult}` (cached for days) |
| `SeasonChart`, `MediaChart` | query | Seasonal, Charts | `Page.media(...)` → `MediaRowItem` |
| `MediaDetails` | query | Media details | `Media(id)` above-the-fold fields |
| `MediaDetailsRows` | query | Media details | `Media(id){characters, staff, relations, stats, rankings}` |
| `MediaCharacters`, `MediaStaff` | query | See all | `Media(id){characters|staff(page)}` |
| `CharacterDetails` | query | Character | `Character(id){… media(page 1)}`; later pages fetch `media` only |
| `StaffDetails`, `StaffMedia`, `StaffCharacters` | query | Staff | `Staff(id){…}` + visible tab; tab pages |
| `StudioDetails`, `StudioMedia` | query | Studio | `Studio(id){… media(page 1)}`; later pages |
| `UserStats` | query | Stats | `Viewer`/`User(id){statistics{anime manga}}` |
| `Favourites`, `FavouritesPage` | query | Favourites | five aliased `favourites` connections; one connection per page |
| `ToggleFavourite`, `UpdateFavouriteOrder` | mutation | Favourites, detail pages | as named |
| `Inbox` | query | Notifications | `Viewer{unreadNotificationCount}` + `Page.notifications(type_in: kept)` |
| `UpdateViewer` | mutation | Settings | `UpdateUser(...)` → `ViewerFields` |

---

## 5. Open points for later tickets

- **Library filters** decide whether `synonyms`, `genres`, `tags{name}` and `countryOfOrigin` go into `LibraryMedia`
  (the largest per-entry payload).
- **Delta sync** via `Page.mediaList(sort: UPDATED_TIME_DESC)`: check that ordering by `updatedAt` is reliable and how
  deletions are caught. This feeds network hygiene and the sync design.
- **Stats list defaults** (3.9): does an unsorted list without `limit` return every item?
- **Rate limits and query complexity**: aliasing trades request count for per-request cost. AniList's rate-limit
  documentation (`docs.anilist.co/guide/rate-limiting`) refused an automated fetch during this audit, so the limits and
  any complexity cap are **unverified here**. The network-hygiene work should confirm them before `LibrarySync` puts
  two whole collections in one document.
- **Unread badge semantics** with social types hidden (3.11).
- **Page 0** on AniHyou's staff page (3.7): whether AniList clamps it to page 1 isn't verified. It doesn't matter for
  v1, which starts at page 1.
