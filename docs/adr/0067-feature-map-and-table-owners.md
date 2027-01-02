# 0067. The Feature map: nine Features, one writer per Viewer table

Status: accepted (2026-12-12), amends ADR-0055 and ADR-0057; amended 2026-12-20, 2026-12-22,
2026-12-24, 2026-12-28, 2026-12-30 and 2027-01-02 (below)

## Context
AniKanso v1 needs its Features named before any screen is built. Every Room entity lives in `core:database`, so any
Feature's `data` can reach any table, and the module graph says nothing about who may write one. A `data` Layer sees
only its own `api` (ADR-0058), so work that spans Features (the sync, the logout wipe, Home's +1 on a Library entry)
can't call from one Feature's `data` into another's. Every write to a Library entry goes through the one Outbox
(ADR-0066). Android can't verify anilist.co links, because that domain's `assetlinks.json` isn't ours, and their paths
carry a slug and a sub-page that `DeepLinkCodec` (ADR-0033) can't read.

## Decision
- **Nine Features.**
  - `auth`: login, the token, logout and the `viewer` row.
  - `home`.
  - `library`: the Library, custom lists, the edit-entry sheet, the Outbox, library sync and the airing schedule of
    Library media.
  - `discover`.
  - `media`: Media details and its "See all" lists.
  - `credits`: character, staff and studio pages.
  - `profile`: the Viewer's profile, stats and favourites.
  - `notifications`: the inbox and airing notifications.
  - `settings`, which becomes a screen inside Profile.
- **One writer per Viewer-owned table.** Only the owner's `data` writes a Viewer-owned table:
  - `library`: `library_entry`, the Outbox and `airing_schedule`.
  - `auth`: `viewer`.
  - `profile`: `favourite` and the stats snapshots.
  - `notifications`: `notification`.

  Catalogue tables are a shared cache: any `data` fills them with what it fetched. Any `data` reads any table. A write
  to another Feature's table goes through a contract in that Feature's `api`, called from the caller's `presentation`.
  `:architecture-tests` checks that only the owner's `data` imports its write DAO.
- **The contracts.**
  - `library:api`: `LibraryEntryActions` (`incrementProgress`, `add`), which apply the Library's rules for completing
    and starting an entry, and `LibraryOutbox`: what waits to be sent, and `flush()`.
  - `profile:api`: `Favourites.toggle(kind, id)`, online-only (ADR-0066).
  - `auth:api`: `ViewerOptions.update(…)`, online-only (ADR-0066).
  - `settings:api`: the device settings that several Features use, starting with the list layout.

  Their shared types live in `core:model`, created now with only these: `MediaType`, `MediaListStatus`,
  `ScoreFormat`, `TitleLanguage`, `MediaTitle`, the staff name language, `FavouriteKind` and `ListLayout`.
- **Cross-Feature work.** Each owner contributes a `SyncStep` (an interface in `core:common`, with an order) with
  `@ContributesIntoSet`, and the Composition root runs the steps in order on every trigger. Logout deletes every
  Viewer-owned table in one Room transaction in `core:database`.
- **NavKeys.** `login`, `logout`, `home`, `library`, `entry`, `discover`, `media`, `character`, `staff`, `studio`,
  `profile`, `stats`, `favourites`, `notifications` and `settings`. A screen's own sub-screens add keys of their own.
  The edit-entry sheet is a destination, `EditEntryKey(mediaId)`, drawn by our own `BottomSheetSceneStrategy` in
  `core:navigation`; the Composition root passes in the Material sheet. Dialogs use Navigation 3's
  `DialogSceneStrategy`.
- **anilist.co links.** Android's intent filters claim `https://anilist.co` on `/anime/`, `/manga/`, `/character/`,
  `/staff/` and `/studio/`. A rewrite table in `app/shared` turns each into our own path, which the codec then decodes:
  `/anime/21/One-Piece/characters` becomes `/media/21`. A Settings row opens Android's "Open by default" page, where
  the user turns them on.

## Consequences
- ADR-0055's "a scene that isn't list-detail goes to `NavDisplay`'s default" no longer holds: sheets and dialogs have
  scenes of their own. The sheet needs ADR-0055's resize-then-back check on the desktop.
- ADR-0057's settings screen is no longer a top-level destination.
- A new Viewer-owned table needs an owner and a line in the wipe transaction, and a `SyncStep` if it's synced.
- Until the user turns them on, anilist.co links open in the browser.
- A serial name is a link already shared: renaming one breaks those links.

## Amendment (2026-12-20): undoing a Remove, and ports for background code
- **`LibraryEntryActions` gains `remove(mediaId)` and `undoRemove(mediaId)`.**
  - `remove` is the sheet's Remove, and the Undo after "Add to Planning" on Discover and Media details. If the add
    hasn't been sent, the Outbox's merge turns "added then removed" into nothing (ADR-0066); otherwise it queues a
    delete.
  - `remove` writes the delete as a Pending edit at once, and keeps the rows it replaced in memory. While "Removed
    ‹title› · Undo" shows, the Outbox skips that entry. `undoRemove` puts the rows back. If the app dies first, the
    delete stands.
- **Background code that needs another Feature's contract** declares a port in its own `domain`, which the Composition
  root binds to that contract.

## Amendment (2026-12-22): what `core:model` holds
- `core:model` also holds `SessionState` (ADR-0069), the cards `MediaCard` and `PersonCard` with the types their fields
  need (ADR-0058), and `MediaSeason`, because `discover:api`'s seasonal chart key carries a season that `media` links to.
- `ViewerOptionValues` is there as well: the Viewer options, or a Guest's, which every `data` Layer reads from the
  `viewer` row and every screen follows.
- The picks of a title and of a name are there too, so every screen shows them the same way.

## Amendment (2026-12-24): `MediaSource`
- `core:model` also holds `MediaSource`, what an anime or manga is made from. `core:database` stores it in `media_detail`,
  which `media` fills and shows.

## Amendment (2026-12-24): when a removal is sent
- **Only a removal that offers an undo waits.** `remove(mediaId, undoable = true)` keeps the rows and holds the entry back
  from the Outbox. The Undo after an add calls `remove(mediaId)`, which waits for nothing.
- **`settleRemove(mediaId)` ends the wait,** once "Removed ‹title› · Undo" has gone, however it went. Whoever offers the undo
  calls it. The Outbox then sees a new Pending edit, and sends it as it does any other.
- **What waits like that doesn't count as pending,** so the Library doesn't say that a change waits to be sent. A flush
  leaves it alone.
- **The logout dialog calls `LibraryOutbox.settleRemovals()`** when it opens. Those removals then count as pending, so it
  asks about them, and their "Undo" goes for good, also when the Viewer cancels. A login as another Viewer counts them
  anyway.
- **What a Sync finds of such an entry** is what an undo brings back, with the edits that waited on top. Nothing would
  fetch it again otherwise.
- **`undoRemove` does nothing** once the entry was added again, or another Viewer has logged in.
- **`EditEntryKey` is in `library:api`,** so any Feature can open the sheet.

## Amendment (2026-12-28): links in descriptions, and the way out to AniList
- **Links in descriptions use the same rewrite table,** on the desktop too, although it gets no links from outside
  (ADR-0048). The Composition root gives `core:ui`'s `DescriptionText` what opens them, `LocalInAppLinks`: only it knows
  every screen. A link the table can't rewrite goes to the browser.
- **The table also takes `http://` and `www.anilist.co`,** which people write in descriptions. The manifest claims only
  `https://anilist.co`.
- **A link that leaves for AniList's site asks Android for the browser,** such as "Open on AniList". Once the user lets the
  app open anilist.co's links, a plain intent for such a page would come back to the app.

## Amendment (2026-12-30): what a heart shows, and who says that a toggle failed
- **`Favourites` also has `heart(kind, id)`,** a flow of whether that is a Favourite and whether it can be changed now, or
  null for a Guest. The hearts on the pages of `media` and `credits` read it from their `presentation`. Their `data` could
  read the `favourite` table itself, but not whether a toggle is on its way.
- **A toggle outlives the page it was asked on.** `profile` finishes it, and `core:ui`'s `HeartTaps` says that it failed and
  offers to try again. The Composition root makes the only one, because it knows the Session.
- **While AniList is asked, what else is stored of that kind keeps the heart as it was tapped.** A Sync's answer may be
  from before the tap.

## Amendment (2027-01-02): `InboxItemType`
- `core:model` also holds `InboxItemType`, what an item of the Inbox tells. `core:database` stores it in `notification`,
  which `notifications` fills.
