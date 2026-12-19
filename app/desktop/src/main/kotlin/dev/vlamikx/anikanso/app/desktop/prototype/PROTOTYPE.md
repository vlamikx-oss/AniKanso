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

## Round two (wayfinder ticket 24, Design language, round two)

The pieces round one left out, all in Shelf. The language is settled, so on these screens the **floating bar (and ← →)
switches the open structural choices of the screen**, Option 1, 2, 3, not languages. The strip's third row,
"ROUND TWO · part", picks the part of the screen and its own controls (score format, advanced scores, manga, lapsed).
Code: `RoundTwo.kt` (the registry of parts and options) and `R2*.kt`, one file per screen.

| Screen | Parts | Options |
|---|---|---|
| Profile | Profile, Stats, Favourites, Edit order | Banner hero · Header card · Tonal row (header, stats cards, favourites tiles) |
| Edit-entry sheet | In Library, Not in Library, Loading, Couldn't load, Guest, Score controls | Status chips · Status menu · Status list |
| Login | Login card uses, Lapsed banner, LoginKey Android, LoginKey desktop, Different user | Plain · Tonal card · Cover collage (card and banner) |
| States | Failed load, 429 countdown, Snackbars, Placeholders, Empty states | Centred · In a card |
| Search | Library search, Discover search, People results, Genre and tag picker, Seasonal bar | Field in the bar · Search bar (field and chips) |
| Credits | See all characters, See all staff, Character, Staff, Studio | Portrait beside · Centred portrait |
| Inbox | Inbox, Inbox Guest, Settings notifications off | List rows · Cards |

Credits loads one character, its Japanese voice actor and the first hero's studio live when it first opens (one more
request, `queries/credits.graphql`); nothing is stored. Without a window:
`./gradlew :app:desktop:prototypeSnapshots -Pout=<dir> -Pscreens=RoundTwo[:Profile,Sheet] [-Pdark=true] [-Pwidth=840]`
writes every part and option.

### Icon-first (the owner's direction, 2026-12-19)

The strip's **Icon-first** toggle, on by default, appears on Home, Library, Discover, Media details and every
round-two screen. It switches to icons and values with tooltips (`IconFirst.kt`: `Hint`, `AppIcons`) in rows, Library's
tabs, the stat strips, Profile's stats, search chips and the edit-entry sheet (`R2SheetIcons.kt`). With it on, the
sheet's options are "Paired rows" and "One field per row". Off shows round two as first drawn.

Verdict (ticket 24, ADR-0074 amended in PR #29): icon-first; Profile option 1; the sheet "Paired rows"; login card
option 2; states option 1; search option 1; person pages option 1; Inbox option 1; no new tokens.

### The owner's question-by-question pass (2026-12-19)

Redrawn to the verdict (`R2Scores.kt`):
- Every score control ends in the same × (tooltip "Clear score"), and nothing clears by tapping a pick again.
  - 100-point: a slider with a typeable value.
  - 10.0: − 1 + with tenths typed.
  - 10-point: a slider with ten stops.
  - Stars: five stars, no caption.
  - Smileys: three faces with tooltips.
- A Smileys score shows its face wherever a score shows (rows, stats, chart labels), never an emoji. A Stars score
  reads ★ 3.
- Dropped is `StopCircle`, AniList's average score `Reviews`, and the standard deviation "± 1.4".
- The refused login reads "Couldn't log in"; the desktop field "Couldn't log in with this token. Get a new one".
- Inbox rows are the title, then what happened.

`PROTO_SCORE=Point3` (or `Point5`, `Point10`, `Point100`) before `prototypeSnapshots` renders in that Score format; in
the window, the strip's score-format row does the same.
