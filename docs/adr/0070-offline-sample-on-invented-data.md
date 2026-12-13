# 0070. An Offline sample on invented AniList data

Status: accepted (2026-12-13), supersedes ADR-0009

## Context
ADR-0009 gave the template an Offline sample: the Rick and Morty `characters` Feature, run with
`-Panikanso.sample.offline=true` on a bundled fake data source. Init removed that Feature. The flag survives as
`BuildInfo.offlineSample`, and all it still does is give the app an empty Room database in memory (`DatabaseBindings`).

AniKanso's Viewer screens show something only with an AniList account, a network and AniList's 30 requests a minute.
These are Home, Library, Profile with its Stats and Favourites, the inbox and the edit-entry sheet. An agent in the
desktop fast loop has no account, and neither does a contributor who hasn't made one.

What the sample isn't needed for:
- **Previews and goldens.** Roborazzi renders a stateless Screen from State built next to it (ADR-0016).
- **The smoke test.** The minified smoke test runs on the live API, never on the sample (ADR-0060).

Fixtures copied from AniList would carry its synopses and cover art, which aren't ours to bundle under the GPL.

Two other places for the fixtures to enter were weighed:
- **One fake transport in `core:network`**, answering each GraphQL operation from hand-written JSON. It covers Apollo's
  parsing, but every operation change means editing untyped JSON.
- **Seeding Room once with the network off.** Search, paging past the seed and flushing edits go nowhere.

## Decision
- **Its job.** The Offline sample lets anyone, agent or human, see and use every screen with no token, no network and
  no rate limit. It doesn't make previews, goldens, or README and store screenshots. CI's smoke test never runs on it,
  so ADR-0060 stands.
- **Fakes at each remote data source.** Each Feature's `data` Layer has a sample fake of its remote data source, bound
  when `BuildInfo.offlineSample` is set.
  - The real repositories, Room (in memory, as now), the RemoteMediator, the Outbox and the SyncSteps all run. Only
    Apollo and HTTP are skipped.
  - An edit goes through the Outbox, and the fake accepts the save.
- **Invented content.** Every title (romaji, English and native), synopsis, character, staff member and studio is our
  own. IDs start at 1,000,000,000, far above AniList's, so none names a real entry.
- **One shared catalogue.** `core:sample` holds, in `core:model` types, the invented media, characters, staff and
  studios, plus the sample Viewer and their Library.
  - A Feature's own fixtures, such as the inbox's notifications, live in its fake and point at catalogue IDs.
  - Profile's fake computes Stats from the sample Library, so the numbers always match it.
  - `presentation` never depends on `core:sample`. Previews and goldens keep building their own State, so editing the
    sample never changes `screenshots/`.
- **Every screen.** Every v1 screen has fixtures:
  - Home: Continue and Airs today.
  - Library: every status and two custom lists.
  - Discover: every Chart row, the current Season and search.
  - Media details, with every row; character, staff and studio pages.
  - Stats; Favourites in all five tabs; the inbox, with each non-social notification type; the edit-entry sheet.

  Some fixtures are edge cases: an adult title (hidden from a Guest), a very long title, an entry with no score and a
  light novel. One Chart holds more than a page of 50, so a second page loads.
- **Times relative to now.** They are computed when the sample starts.
  - Airs today has episodes earlier and later that day.
  - The Season is the real current one.
  - Continue's order and the notification times count back from now.
- **No images.** Fixtures carry `coverImage.color` and no image URLs. Coil shows the colour placeholder, as the live app
  does while an image loads, and so do banners and avatars.
- **A sample Viewer, nothing outside the process.** The sample starts with the sample Viewer logged in.
  - Log out leaves a Guest over the sample Catalogue.
  - Log in logs the sample Viewer back in at once, with no Custom Tab and no PIN page.
  - The Session lives in memory, as the database does. The sample never reads or writes the encrypted session file or
    the desktop keyring (ADR-0069).
  - It schedules no background work and posts no system notifications.
  - Device settings, such as the theme and the list layout, stay shared with the live app.
- **Enforced.** In the sample, `core:network`'s AniList client refuses every request with a new AF rule's error, so a
  Feature without its fake fails loudly instead of calling AniList. "Works in the Offline sample" joins a Feature's
  definition of done.
- **Never released.** `ciRelease` refuses `-Panikanso.sample.offline=true` with an `[AF-RELEASE-…]` error. `ciSmoke`
  still accepts it on a developer's machine, to narrow a failure down (ADR-0060).

## Consequences
- **Release builds carry the fakes.** The flag reaches the app at runtime, so every build compiles in the fakes and
  `core:sample`. That's a few tens of KB of code and invented text, kept whole on the desktop, which isn't shrunk
  (ADR-0047). A published build can't turn them on.
- **Upkeep.** Each Feature's implementation issue ships its sample fake and its slice of the catalogue, and a new remote
  operation needs a fake answer.
- **What it doesn't test.** The sample never runs Apollo, its JSON parsing or HTTP; the minified smoke test on the live
  API does (ADR-0060). Text over real cover art is judged in the live app.
- **A new module.** `core:sample` depends only on `core:model`, and the `data` Layers depend on it from their main
  source set.
- **Template residue.** ADR-0060, `docs/RELEASING.md` and the comment in `.maestro/smoke.yaml` still describe the Rick
  and Morty flow. Removing what's left of the template's sample replaces them.
- **Glossary.** **Offline sample** is redefined, and **Sample** is dropped, since init removed the Feature it named.
