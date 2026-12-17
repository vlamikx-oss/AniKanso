# 0074. The design language: Shelf, a vermilion seed and the sumi ensō icon

Status: accepted (2026-12-17)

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
