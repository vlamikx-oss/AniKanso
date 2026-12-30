# 0074. The design language: Shelf, a vermilion seed and the sumi ensō icon

Status: accepted (2026-12-17), amended 2026-12-19 by the Design language, round two ticket (below), amended 2026-12-19 by ADR-0077, and on 2026-12-20 (below)

## Context
The template draws Material 3 as it comes: `SeedColor` is the template's green (`core:designsystem`'s
`ColorSchemes.kt`), turned into a TonalSpot scheme by MaterialKolor (ADR-0056), with dynamic colour on Android 12+.
The launcher and window icons are the template's. The brief settled what the theme must offer (dynamic colour, the
cover-art colour on detail screens, an AMOLED black variant, a custom accent) and two list layouts, Standard and
Compact, under one global toggle. Earlier tickets settled what each screen holds; none said how it looks.

A throwaway prototype (branch `prototype/13-design-language`, never merged) drew three languages over Home, Library,
Discover and Media details, on live AniList titles at phone and tablet widths, light, dark and AMOLED:
- **A, Shelf:** Material 3 tonal cards; a Standard row is a card with a progress bar and a separate +1 button; Media
  details opens on the banner, and the cover colour themes the whole screen.
- **B, Ink:** neutral surfaces and hairlines, serif titles; an ensō ring is both the progress and the +1 button;
  the cover colour is an accent only.
- **C, Poster:** cover art first; Standard is a poster grid with the progress and +1 on the cover; Media details is
  immersive, over the blurred cover.

A fourth, A's cards with B's ring, was drawn and turned down. With the ring on the cards only, the same +1 would look
different on Media details and in the edit sheet; with the ring everywhere, a 44 dp ring in a Compact row is cramped.

## Decision
- **The language is Shelf.** Material 3 tonal surfaces, Material's default type, and the shape scale 8, 12, 16, 24
  and 32 dp (extra small to extra large).
- **The Standard item** is a card (`surfaceContainerLow`, large shape) with:
  - the cover, 72 × 104 dp with 12 dp corners;
  - the preferred title on two lines, then the format and "Ep 7 in 2d" for an airing anime;
  - the marks: "2 new", "Rewatching" or "Rereading", "Caught up", or the status where the tab calls for it;
  - a progress bar, "Ep 9 / 12" and the score in the Viewer's format;
  - a separate tonal +1 button on Watching and Rewatching rows, disabled at the aired count or the total.
- **The Compact item** has no card: a 40 × 56 dp cover, the title on one line, and the progress, score and marks on a
  second line, with a "+1" text button. Compact drops the format, the airing countdown and the progress bar.
- **The ensō is the icon's alone.** No ensō ring in the app: the +1 is the same button on every screen.
- **Media details' hero** is the banner, 210 dp on a phone, fading into the surface, or a cover-colour gradient
  without one. The `extraLarge` cover overlaps its lower edge with the title and the format line beside it. The
  Library entry sits in a tonal card below.
- **Colour:**
  - The brand seed is vermilion, `#D9381E`, in place of the template's green. It is the scheme where dynamic colour
    isn't available (the desktop, Android before 12).
  - Dynamic colour on Android 12+ stays the default.
  - A custom accent replaces both. The eight swatches are red `#E53935`, orange `#FB8C00`, yellow `#FDD835`, green
    `#43A047`, teal `#00897B`, blue `#1E88E5`, purple `#8E24AA` and pink `#D81B60`.
  - Every seed (brand, accent, cover) is built as TonalSpot, as Android builds the wallpaper's.
  - On Media details, `coverImage.color` themes the whole screen: surfaces, containers and accents. Without a cover
    colour, the screen keeps the app's scheme.
  - **AMOLED black** is a dark scheme whose background, surface, `surfaceDim` and `surfaceContainerLowest` are
    `#000000`. The containers step up in neutral greys: `#0B0B0C`, `#121214`, `#1A1A1D` and `#232327`, with
    `surfaceBright` at `#2A2A2E`. The cover scheme gets the same treatment.
- **Tokens** in `core:designsystem`:
  - the minimum column width, 340 dp, for Standard and Compact: one column on a phone, two at 840 dp beside the rail;
  - the poster width in Discover's and Media details' rows, 128 dp;
  - the cover corner, 12 dp;
  - the maximum content width, 840 dp, for Profile and for Media details on a wide window.
- **The icon is the sumi ensō.**
  - The artwork: an ink (`#1D1B18`) brush ring, open at the bottom, with dry bristles on its tail and a vermilion
    seal in the gap, on washi (`#F3ECDD`).
  - On Android it is an adaptive icon: a background layer, a foreground layer inside the 66 dp safe zone, and a
    monochrome layer for themed icons.
  - The desktop uses one SVG of the same layers, cut to the visible 72 dp as a tile with 16 dp corners.
  - The prototype branch's `make_icons.py` holds the geometry.

## Consequences
- `SeedColor` changes, so every place without dynamic colour turns vermilion, the desktop included.
- Settings gains a custom accent (with "None" for dynamic or brand colour), AMOLED black (with dark) and, on
  Android 12+, dynamic colour on or off. They join the theme setting of ADR-0057, which stands.
- The design system gets a cover theme: a composable that builds a cached TonalSpot scheme for a cover colour, in the
  app's light, dark or AMOLED mode. Media details wraps itself in it.
- The template's `anikanso.png` and the Android launcher resources are replaced by the ensō layers.
- The remaining components (Profile and its charts, the edit-entry sheet, the login card, the error states, search
  and the genre and tag picker, "See all" lists and credit pages) are drawn in Shelf by a second prototype ticket.
  It may add tokens; changing these amends this record.
- ADR-0056 stands: MaterialKolor's core artifact builds every scheme, the cover's and the accent's too.

## Amendment (2026-12-19): Design language, round two
A second throwaway prototype on the same branch drew the remaining components in Shelf. The owner then asked for an
app that is more icon-based and self-descriptive where it suits, always with hints, and more compact. The prototype
drew that too, with a toggle to compare it against the first drawing. Decided:

- **Icon-first, always with hints.**
  - Where an icon says it plainly, the icon and the value replace a text label.
  - Every icon-only control and icon-led value has a Material 3 plain tooltip that names it: on hover on the desktop,
    on long-press on Android. The same text is its screen-reader label, such as "Episode 9 of 12" or "Your score: 8.5".
  - Titles, sentences, errors, info rows and the navigation bar's and rail's labels stay words.
- **The Standard and Compact items** read, in place of the wording above:
  - the progress is an episode or chapter icon and "9 / 12" (tooltip "Episode 9 of 12");
  - the score is a star and the value in the Viewer's format, Stars too (★ 3); a Smileys score is its sentiment
    icon, never an emoji;
  - the airing countdown follows a clock;
  - Rewatching or Rereading, Caught up and the status are icons with tooltips; "2 new" stays a badge with words;
  - the +1 button has a tooltip.
  The covers, the card, the progress bar and every token stay.
- **Elsewhere:**
  - Library's status tabs are an icon and the count, and the selected tab also shows its word; Custom list tabs keep
    their names.
  - Stat displays (Media details' strip, Profile's stats cards, the Stats totals) are an icon and the value.
  - Search's filter chips show the icon and the filter's name when unset, and the icon and the value when set.
- **Icons:** Material Symbols Rounded, outlined when idle or unselected, filled when selected or on. Each meaning has
  one icon across the app. For example:
  - `smart_display` for episodes;
  - `star` for the Viewer's own score;
  - `reviews` for AniList's average score and `insights` for its mean score;
  - `play_circle`, `pause_circle` and `stop_circle` for Watching, Paused and Dropped.

  They are copied into `core:designsystem` as vector resources (Apache-2.0), an outlined and a filled file per icon,
  so they bring no library. AndroidX's `material-icons-extended` is frozen at 1.7 and has no rounded outlined style.
- **The components:**
  - Profile opens on the banner, like Media details: a 96 dp avatar over its edge, the Anime and Manga stats cards
    stacked, favourites titled under the cover.
  - The edit-entry sheet has no footer. One row of six status icons comes first; the selected one widens to show its
    word. Then come icon-led fields, the short ones paired: progress beside rewatches, Started beside Completed, and
    Hide · Private · Remove in one row.
  - One score control per Score format, each ending in the same × that clears the score:
    - 100-point: a slider, with the value beside it that can be typed;
    - 10-point decimal: − 1 + with tenths typed;
    - 10-point: a slider with ten stops;
    - Stars: five stars;
    - Smileys: three sentiment icons.
  - The login card is a tonal card with an icon, and the lapsed banner is a tonal card too.
  - One state component, centred where the content would be, serves every failed load and empty state.
  - Search's field takes the top bar's place.
  - Character and staff pages put the portrait at the left, at Media details' cover size.
  - The Inbox is full-width rows, unseen ones tinted: the title or name, then what happened ("Episode 5 aired").
- **Tokens:** none added. The avatar and the chart bars are Profile's own layout values.

Consequences:
- `core:designsystem` gains the icon set and a tooltip wrapper beside the Shelf tokens. Every Feature takes icons from
  that set, not from a library.
- The deferred components are drawn, so the second prototype ticket the consequences above name is done.

## Amendment (2026-12-19): ADR-0077
- **Dynamic colour on every Android device.** minSdk is 31, so Wallpaper, the default on Android, is offered on every
  Android device. The vermilion seed is the scheme on the desktop, and on Android when the Colour setting picks it.
- **The cover theme.**
  - It builds its scheme from the card's `coverImage.color` in Room, so Media details' first frame is already themed.
  - Its cache is a process-wide in-memory LRU of 32 schemes, keyed by colour, dark mode and AMOLED black (the Pure
    black Setting), and never written to disk.

## Amendment (2026-12-20): icons, Pure black and the splash
These rules settle what the Decision left open.
- **The icon set.** Material Symbols Rounded at weight 400, grade 0 and optical size 24. Each icon is committed as two
  vectors, outlined (fill 0) and filled (fill 1), under REUSE as Apache-2.0. There is no icon library:
  `material-icons-extended` is frozen and has no rounded fill axis. `AppIcons` holds one entry per meaning, and
  `[AF-UI-04]` refuses `androidx.compose.material.icons`.
- **Where icon-first stops.** Status pills on catalogue cards and posters are words, like the "2 new" badge, so a
  card's long-press stays its context menu. Score badges use `reviews`, and ★ appears only in the score display.
  Airs today's episode is icon-led.
- **A long-press inside a row with a context menu** (Android) shows the tooltip on a hinted value or an icon button,
  and opens the menu anywhere else. A screen reader gets both.
- **Pure black's colours.** Background, surface, `surfaceDim` and `surfaceContainerLowest` are `#000000`. The
  containers step up through `#0B0B0C`, `#121214`, `#1A1A1D` and `#232327`, and `surfaceBright` is `#2A2A2E`. Light
  ignores it.
- **The splash and the desktop icon.** Android's splash shows the ensō on washi in light and on ink in dark. On the
  desktop, the SVG is the window icon, and a committed 512 × 512 PNG made from it is the packages' icon.

## Amendment (2026-12-23): no red accent
- **Seven accents.** Red `#E53935` is gone from the Colour setting: beside vermilion `#D9381E`, its swatch and its
  scheme looked the same. Vermilion stays, as it is the app's own colour. The accents are orange, yellow, green, teal,
  blue, purple and pink, with the seeds the Decision gives them.

## Amendment (2026-12-26): a long-press on a row of the Library or Home edits its entry
The menu of a row in the Library or on Home has one item, "Edit entry", so a menu on a long-press was a needless second
tap. A long-press now opens the edit sheet at once. It still shows the tooltip on a hinted value or an icon button. A
right-click, Shift+F10 and the Menu key open the menu as before, and a screen reader gets "Edit entry" both ways. Other
rows and cards keep their menu on a long-press, unless they say what it does.

## Amendment (2026-12-26): a long-press in Discover opens the edit sheet, which suggests Planning
A long-press on a title in Discover also opens the edit sheet at once, for a Viewer. A right-click, Shift+F10, the Menu
key and a screen reader's actions keep both "Edit entry" and "Add to Planning". A Guest has none of it.

For a title that isn't in the Library, the sheet suggests Planning: its tile has the primary colour and the first
keyboard focus, so Enter picks it, and a screen reader says "Suggested". That isn't a selection. Nothing is added before
the Viewer picks a status.

## Amendment (2026-12-26): Home has a block for the anime and one for the manga
One list of cards with everything to continue told anime from manga only by a small icon, and left out the shows the
Viewer waits for. Home now has two blocks, in sections:

- **Anime:** Continue watching, New episodes (airing, with episodes to watch) and Airing (Caught up, the next episode
  first). **Manga:** Continue reading. An entry is in one section, and an empty section or block is hidden.
- **Told apart** by the heading's words and its filled icon, and by colour: the scheme's primary for the anime and its
  tertiary for the manga, in the headings, the marks and the manga's +1. `BlockTheme` makes both.
- **A section shows its first rows**, three of an anime section and five of the manga, and "Show all" unfolds the rest.
- **Side by side** where both blocks have at least 340 dp, each with its own scrolling.
- **The rows** are flat on the block: the cover, the title, the progress, the countdown and the marks, with +1. They
  leave out the format, the score and the progress bar, which don't help to pick what to watch next. The Compact list
  layout makes the cover, the title and the button smaller.

The Standard and Compact items stay as they are in the Library.

## Amendment (2026-12-28): the charts are shared components

Media details shows charts as well, so they are `core:designsystem`'s and not Profile's own: `VerticalBars` and
`StackedBar`, drawn on a Canvas from plain values, without a chart library. Their sizes are in the components.

- **Colours** come from the current scheme only, so that they follow a cover and Pure black: `primary` for the bars; for
  the segments `primary`, `secondary`, `tertiary` and then their containers, which are pale and have an edge in the strong
  colour. A segment keeps its colour when another is empty.
- **Values** show in a tooltip on hover, a tap or focus. A chart is one Tab stop, and the arrow keys go through it. A
  screen reader hears one description with every value.

## Amendment (2026-12-30): the average score is a half star

AniList's average score is `star_half` everywhere it shows, in place of `reviews`: a star in a speech bubble was too
detailed at the size of a poster's badge. The full star still means the Viewer's own score, and ★ appears only in the
score display. The two are related on purpose: the average always has a percent sign, and the hint and the screen
reader's label stay "Average score: 85%". A plain star was turned down because it is the Viewer's own score, and a thumb
up because the owner liked the half star more.

## Amendment (2026-12-30): the sheet that adds a title suggests no status
This replaces the suggestion of 2026-12-26. The Viewer picks a status with a click anyway, and a filled Planning looked
like one that was picked already. For a title that isn't in the Library, every status now looks the same, none has the
keyboard focus when the sheet opens, and Enter adds nothing until a status has the focus. "Add to Planning" in the menus
and on the details page stays: it says what it does.
