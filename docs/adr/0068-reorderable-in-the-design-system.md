# 0068. Drag to reorder with Reorderable, inside the design system

Status: accepted (2026-12-12), amended 2026-12-22 and 2027-01-01 (below)

## Context
The Viewer reorders their Favourites, a feature kept from AniHyou. The Favourites screen is an adaptive grid used with
touch on Android and with a mouse on the Linux desktop, and it must also work by keyboard and screen reader.

Compose Multiplatform 1.13 gives drag gestures, `animateItem` and drag and drop between components, but no reorderable
lazy list or grid. Swapping items as the drag passes them, scrolling near the edge and keeping the dragged item alive
while it scrolls are left to the app.

The options:
- **A context menu only** (move to start, earlier, later, to end). It needs no dependency, but moving one item far takes a
  dozen clicks.
- **Our own drag code.** We would write and maintain the gesture, the hit testing across grid cells, the autoscroll and
  the animation, on both targets.
- **`sh.calvin.reorderable`** (Calvin-LL/Reorderable) 3.1.0 from April 2026, the newest stable. It is Apache-2.0, which
  GPL-3.0 code may use (ADR-0064). It is Compose Multiplatform with Android and JVM artifacts, and covers lazy lists and
  grids with drag handles. AniHyou uses it. It is built against Compose 1.7.0 and Kotlin 1.9.0, and Gradle resolves
  Compose to ours.

## Decision
- **`sh.calvin.reorderable:reorderable` 3.1.0** goes in `gradle/libs.versions.toml`. It is an `implementation`
  dependency of `core:designsystem` and of nothing else.
- **`core:designsystem` wraps it** in a reorderable adaptive grid:
  - each item has a drag handle;
  - "Move earlier" and "Move later" are both screen-reader actions and context-menu entries, so keyboard and screen
    reader users reorder without dragging.

  Features use that component and never import the library, as ADR-0056 does for its libraries.
- **Its first user** is the Favourites screen's Edit order mode, in `profile`.

## Consequences
- The pull request that adds it runs two smoke tests:
  - the desktop smoke test (`ciDesktopSmoke`, `[AF-RELEASE-06]`), because the desktop app bundles a trimmed Java
    runtime;
  - the minified smoke test (`[AF-RELEASE-05]`), because R8 sees a new library.
- The library's Compose baseline is old. A Compose update that breaks it shows up in those smoke tests. Then we pin it,
  fix it upstream, or replace it with our own code behind the same component.
- If Compose gains a reorderable lazy grid, the component moves to it and the dependency goes.
- Renovate updates it on its own, outside the `kotlin` and `compose-multiplatform` groups.

## Amendment (2026-12-22): the app's catalog, and the component
- The library is in `gradle/app.versions.toml` (`appLibs`), not `gradle/libs.versions.toml`: the template doesn't have
  it, and Renovate updates only that file (ADR-0029).
- The component is `ReorderableAdaptiveGrid`. It reports a drag once, when the tile is dropped. A tile's menu offers
  only the moves it can make, so the first tile has no "Move earlier" and the last no "Move later".
- A click on a tile opens its menu too. The tile has no action of its own while it is being put in order, and a screen
  reader would otherwise offer a click that does nothing.

## Amendment (2027-01-01): how Edit order saves
- **Edit order fetches the whole kind again before it starts,** however new the stored one is: AniList gets a place for
  every Favourite of the kind, so one that was added elsewhere mustn't be missing.
- **Adult media that the Viewer doesn't see keep their places.** The others are put in order around them.
- **Saving outlives the screen,** as a toggle of a heart does (ADR-0067). `core:ui`'s `HeartTaps` says that it failed and
  offers to try again. Changes of the Favourites go to AniList one at a time, so a heart and an order can't undo each other.
- **An order that can't be sent stays on the screen.** Offline, "Done" is disabled. On a lapsed Session it asks for the
  login and the order is still there afterwards.
