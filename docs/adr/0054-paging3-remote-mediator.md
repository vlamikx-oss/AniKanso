# 0054. Paging 3 with a RemoteMediator for paged lists

Status: accepted (2026-11-21), amended 2026-12-22, 2026-12-23, 2026-12-26, 2026-12-27, 2026-12-28 and 2027-01-02 (below), amends the blueprint's Layer dependencies (§3), its screen shape (§7) and the spec's ViewModel seam. The owner chose Paging 3 with a `RemoteMediator` and confirmed the change to the ViewModel seam and the screen's signature for paged lists on 2026-11-21, over paging by hand in the ViewModel.

## Context
Ticket 05 pages the characters list. The owner asked for a standard, idiomatic paging library instead of a cursor written by hand in the ViewModel. AndroidX Paging 3 is multiplatform: `paging-common`, `paging-compose` and `paging-testing` ship desktop and Android variants. Room 3 has `room3-paging`, which lets a DAO return a `PagingSource`. Store5 and a network-only `PagingSource` were the alternatives. Store5 brings a second caching model next to Room. A network-only source would page past the Room cache, so the list would no longer work offline (ADR-0007).

## Decision
- **Paging 3, cache first.** A Feature's `data` Layer builds a `Pager` whose `PagingSource` is a Room query, and whose `RemoteMediator` loads each page from the network into Room. A refresh loads the first page again and replaces the cache. An append loads the page after the last one cached. The UI only ever shows what is in the database.
- **Where the list continues.** The `remote_keys` table holds the next page of each paged list, under a label of its own. The mediator writes it in the same transaction as the page (`withWriteTransaction`).
- **Libraries.** `paging-common` in a Feature's `domain` (`api`), `room3-paging` in `core:database` (`api`), `paging-compose` in `presentation`, and `paging-common` with `paging-testing` in `core:testing`, whose helpers take `PagingData`. Paging takes one version, which Room's paging support builds on.
- **`domain` may depend on `paging-common`.** A repository returns `Flow<PagingData<T>>`. `paging-common` is plain Kotlin with coroutines and no platform types, so `domain` stays pure Kotlin. This amends the blueprint's list of what `domain` may use (coroutines and `core:common`).
- **Experimental API.** `RemoteMediator` needs `@OptIn(ExperimentalPagingApi::class)`. ADR-0014 allows that opt-in where the API is used, in `data`.
- **The Contract and its tests.** `PagingData` can't be compared, so it stays out of a Contract's State. The ViewModel gives it out as its own stream, `cachedIn(viewModelScope)`. The UI collects it with `collectAsLazyPagingItems()`, and a retry goes straight to Paging, which repeats the load that failed. A pure function turns Paging's load states into what the screen shows: loading, failed, empty, or the items followed by a loading or failed next page. The ViewModel seam tests the stream through `showPaged` from `core:testing`, which presents it the way a lazy list does, scrolls and retries, and asserts on items and that derived status.
- **A paged screen's signature.** The blueprint's `XxxScreen(state, onEvent)` becomes `XxxScreen(items: LazyPagingItems<T>, …)` for a paged list, plus the State and `onEvent` once the Contract has something in them. It stays stateless: a screenshot test gives it a fixed list with `flowOf(PagingData.from(items, sourceLoadStates)).collectAsLazyPagingItems()`, with no ViewModel.

## Consequences
- The characters cache is version 2 of the database. Version 1 moves to it by an auto-migration, which a test runs against the version 1 schema.
- A State/Event round trip no longer covers loading and retry of a paged list. Those are Paging's, and the ViewModel seam tests them through the presented stream instead of Turbine.
- In paging-testing 3.5.3 `asSnapshot` fails when a `RemoteMediator`'s refresh fails or when a refresh shrinks the list. Those repository tests use `showPaged` instead. Revisit when paging-testing fixes it.
- A Feature that pages another list adds its entity, a label in `remote_keys`, and a mediator of its own.

## Amendment (2026-12-22): paged lists of the Catalogue share a table and a mediator
- **One table.** `paged_list_item` holds the order of every paged list of media or people: a label, a position, and the ID of a row in `media` or `person`. The titles themselves are stored once. A Feature no longer adds an entity for a list.
- **One mediator.** `CatalogueList` in `core:database` is the mediator of them all. A Feature's `data` Layer gives it a label, a TTL and the request for one page. It refreshes when the label is past its TTL, replaces the list in one transaction, and appends pages of 50 until AniList has no next page, or the list reaches its own limit or the 5,000 items AniList gives out at most.
- **The label names the request.** `pagedListLabel` builds it from the list, its filters in a fixed order and whether adult media are in it, so the same request always finds the same rows.
- **A row of the landing is the start of the same list.** It reads the first items from Room, without `Pager`, and fills the first page of the label the whole list opens on.
- **`Pager` reads less at a time than a page of AniList** (`CataloguePaging`). Paging asks for the next page once it has read all that is cached, so reading 50 at a time would request page 2 as soon as a list opens.

## Amendment (2026-12-23): a refresh someone asks for reports back
- **The mediator says when a refresh is over.** `CatalogueList.mediator()` takes a callback with the failure, if there was one. The ViewModel uses it for `refreshing` in its State and for the "Couldn't refresh" snackbar, and ignores it when nobody asked. Paging's load states don't tell enough: they are conflated, so a fast refresh may never show in them, and they don't say who asked.
- **Loading and retry stay Paging's.** The refresh itself still goes through the UI's `LazyPagingItems`, which the ViewModel asks for with a side effect. A refresh past Paging would leave it believing that the old list's end is the new one's.
- **An old list's next page waits for its refresh.** When that fails, Paging reports nothing about the next page. The pure function over the load states therefore shows "Couldn't load more" at the end of what is stored, and Paging's `retry()` repeats the refresh.

## Amendment (2026-12-26): one request can bring the starts of several lists
- **`CatalogueListStarts` writes first pages too.** Media details gets its characters, staff and relations from one request, which saves two of AniList's 30 a minute. One transaction puts each in its own `paged_list_item` label, as `CatalogueList` would, and all three are due again when one of them is missing or past its TTL.
- **Those pages hold 25 items, not 50.** AniList gives at most 25 items of a list inside a media, whatever the query asks for. A mediator that continues such a list has to ask for pages of 25, or it would skip items.

## Amendment (2026-12-26): the whole lists of a title page by 25
- **`CatalogueList` takes the size of its pages.** The lists of a title's characters, staff and Recommendations go on where their starts end, with `NESTED_PAGE_SIZE`, the 25 that AniList gives of a list inside a media. The Recommendations are a fourth list in the request that brings the starts. AniList gives all relations at once, so they are a list of one page.
- **`CataloguePaging` stays the same for them.** After each write Paging reads its first load again, around what shows. A wide window shows about 40 posters, so with less than that the list would jump. The first load is more than one page of 25, so opening such a list fetches its second page at once.
- **A start says whether there is more.** `CatalogueListStarts` gives `hasMore` with the first items: either the device has more of them, or AniList does. The page shows "See all" by it.
- **Shared pieces.** `pages` and `pagesByAdult` in `core:database` make the `Pager`s of every Feature's list. What a list shows by Paging's load states, and its loading, failed and last rows, are in `core:ui`, which takes `paging-compose` for them.
- **Hidden pages are skipped, up to page 4.** Paging asks for the next page when someone nears the last item. If the first page has only adult media, and those are hidden, there is no item and the list would load for ever. So a refresh goes on by itself until something shows, and gives up after four pages: AniList answers 30 requests a minute. Then the list counts as empty, also when it is opened again.
- **A page can bring its owner.** The requests of a title's lists ask for the card of that title too, and it is stored with the page. So a list that was opened by a link knows whether its title is adult and has to be hidden, at no extra request.

## Amendment (2026-12-27): one request can bring a snapshot and the first pages of its lists
- **`SnapshotWithLists` stores both.** A character's page asks once for what is known of the character and for the first of their titles. One transaction writes a snapshot and one `paged_list_item` label for each list. The page is as old as its oldest part, so all of it is fetched again when one part is missing or past its TTL, and a refresh repeats the one request.
- **`CatalogueList` with `startsStored` never asks for page 1.** Its list goes on where the stored one ends. `pagesOnceStored` waits for the first page, and starts a new `Pager` each time that page is stored again, so the end of an old list isn't taken for the new one's.
- **The list opens with its tab.** A `Pager` asks for the second page as soon as it is collected, as 25 items are less than its first load. The ViewModel therefore collects it once the tab is first open, and opening the page stays one request.

## Amendment (2026-12-27): a list can have each item once
- **`CataloguePage.mergeEdges` says how.** AniList lists a title again for each thing that a staff member did on it, and a character again for each title that they are played in, on any of its pages. With it, `CatalogueList` keeps the item where it came first, and merges the edge of the other one into its own, in the transaction that stores the page. The roles on a title are joined that way, and a character keeps the newest title.

## Amendment (2026-12-28): the starts of a title's lists come with its stats
- **`CatalogueListStarts` stores one more part with the lists.** The request for the starts also brings a title's stats, which aren't a list. They go into `media_section` (ADR-0065) in the same transaction, and all of it is due again when a list or the stats are missing or past the TTL.
- **No lists counts as nothing stored,** even with the stats there. A login clears the lists while a page may be open, and only a page with nothing stored is fetched again by itself.

## Amendment (2027-01-02): the Inbox goes on by its count
- **The Inbox has no row in `remote_keys`.** Every Sync adds to its start and drops its end, so a stored next page would be wrong after each. Its mediator works the next page out from how many items are stored (ADR-0075).
