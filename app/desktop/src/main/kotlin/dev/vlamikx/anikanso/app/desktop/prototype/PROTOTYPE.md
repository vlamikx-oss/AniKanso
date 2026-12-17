# Design language prototype (wayfinder ticket 13)

**Throwaway.** This folder, `app/desktop/src/main/resources/prototype/` and the two `prototype` tasks in
`app/desktop/build.gradle.kts` live only on the branch `prototype/13-design-language`. It is never merged: the
validated decisions go into the ticket's answer, and the real components are written fresh in `core:designsystem`.

## The question

What does AniKanso look like: the launcher icon, the theme tokens (dynamic colour, cover-art colour, AMOLED black,
custom accent), the Standard and Compact items, and the Media details hero, drawn over Home, Library, Discover and
Media details as the earlier tickets settled them.

## Run it

    ./gradlew :app:desktop:runDesignPrototype

It loads ~70 real titles from AniList at launch (two requests, about 8 rate-limit units, nothing stored: the repo
keeps no AniList data, ADR-0070) and invents the Viewer's Library over them. Needs the network.

- **Floating bar at the bottom, or ← and →:** switches the variant.
- **Strip at the top** (the prototype's own controls, not a design): the screen (Icon, Theme tokens, Home, Library,
  Discover, and Media details of three heroes in three cover colours), the frame (phone 412 dp, tablet 840 dp, the
  whole window), dark, AMOLED black, the colour source (brand, a stand-in for Android's wallpaper colour, a custom
  accent) with its swatches, Standard or Compact, and Viewer or Guest.
- Tap any title for its Media details; +1 works in memory (and shows "N changes waiting to sync").

Without a window: `./gradlew :app:desktop:prototypeSnapshots -Pout=<dir> [-Pdark=true] [-Playout=Compact]
[-Pwidth=840] [-Pscreens=Home,Library,Discover,Details,Icon,Theme|Shell] [-Phero=0|1|2] [-Pguest=true]` writes PNGs.

## The variants

**F · Final** is the owner's pick, recorded in ADR-0074, and the variant the window opens on: A's Shelf screens and
tokens, the vermilion brand seed (the strip's first Brand swatch), the cover colour theming all of Media details,
and icon concept 2, the sumi ensō, which is also the window's icon. A mix of A's cards with B's ensō ring was drawn
as D (commit `99eb17e`) and turned down. A, B and C stay for comparison.

| | A · Shelf | B · Ink | C · Poster |
|---|---|---|---|
| Surfaces | Material 3 tonal cards | neutral, hairlines, no cards | cover art, dense |
| Type | Material default | serif headlines and titles, small caps labels | extra-bold headlines |
| Standard item | card: cover, title, meta, marks, progress bar, score, a separate +1 button | row: small cover, title, small-caps meta, the **ensō ring** as progress and +1 | **poster** in a grid: progress edge, marks and +1 on the cover |
| Compact item | small cover, one line, progress, +1 | **text only**, the progress is the line under the row | dense card: small cover, thin bar, round +1 |
| Airs today | portrait cards, time on the cover | a timetable: the time above each cover | banner cards |
| Library tabs | Material tabs with count badges | text tabs, counts in grey | pills |
| Anime / Manga | segmented button | two serif words | one pill with a filled half |
| Media details | banner, cover over its edge; screen re-themed (TonalSpot) | no banner; cover colour as an accent only (Fidelity) | blurred cover behind a centred hero; screen re-themed (Content) |
| App palette | TonalSpot | Neutral | Expressive |
| Column token | 340 dp | 360 dp | posters 116 dp, Compact 360 dp |
| Icon concept | 1, progress ensō | 2, sumi ensō with a seal | 3, ensō and play |

The launcher icons are real SVGs in `resources/prototype/icons/`, written by `make_icons.py` (adaptive background,
foreground and monochrome layers, and the desktop's composite).

## Not in this round

Profile (stats cards, charts, favourites, Edit order), the edit-entry sheet and its five score controls, the login
card's variants, the lapsed banner, `LoginKey`, the error and empty states, search mode and the genre and tag picker,
"See all" lists and credit pages. They come in a second round, drawn in the language picked here.
