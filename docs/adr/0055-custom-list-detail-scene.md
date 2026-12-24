# 0055. A list-detail scene of our own in `core:navigation`

Status: accepted (2026-11-21), takes spike S4's fallback and amends the blueprint's adaptive scenes (§6, §8) and the dependencies of `core:navigation` (§3). The owner accepted it on 2026-11-21. Amended 2026-12-12 by ADR-0067 and 2026-12-24 (below).

## Context
Ticket 06 adds the character detail beside the list on a wide window. The blueprint planned Material 3 Adaptive's `ListDetailSceneStrategy` (`org.jetbrains.compose.material3.adaptive:adaptive-navigation3` 1.3.0), and spike S4 was to prove it on desktop, with "a custom `SceneStrategy` in `core:navigation`" as the fallback.

On desktop it showed the panes side by side on a wide window and one at a time on a narrow one. After the window was resized between the two and the user went back, the window went blank and stayed blank: no list, no detail, and clicks reached nothing. 1.4.0-alpha01 does the same. A first custom strategy that only handled two panes, leaving the narrow window to Navigation 3's own single-pane scene, went blank the same way. That points at `NavDisplay` (JetBrains `navigation3-ui` 1.2.0, the newest for desktop). It decides which of the scenes on screen draws each entry, and after a scene change that came from a resize, with no change to the back stack, an entry could stay assigned to a scene that was no longer drawn. Turning `NavDisplay`'s transitions off didn't help.

## Decision
- **Our own list-detail scene.** `core:navigation` has `ListDetailSceneStrategy`, `rememberListDetailSceneStrategy()` and the entry metadata `ListDetailPanes.list(detailPlaceholder)` and `ListDetailPanes.detail()`. It shows two panes from 600 dp wide (Material's medium width, so an unfolded foldable and a tablet in portrait get both) and one pane below that. The list pane is 40% of the width, at most 360 dp.
- **One scene for the whole flow.** The strategy also draws the narrow window's single pane, and its scene keeps the list's key in every state: one pane or two, with a detail or without. `NavDisplay` then never splits the list and the detail between two scenes, which is what went wrong. The scene slides between the list and the detail itself.
- **A detail takes the place of the detail.** Picking another item in two panes replaces the detail on top of the back stack, with `Navigator.navigate(key, replaces)`, so back returns to the list instead of walking through every detail seen.
- **`core:navigation` depends on Compose and `navigation3-ui`,** for `Scene` and `SceneStrategy`. It still draws no theme of its own: the Composition root passes the line between the panes.
- **No Material 3 Adaptive dependency** for now. The supporting-pane scene of the blueprint isn't needed by any ticket yet.

## Consequences
- On a narrow window, predictive back doesn't preview the list behind the detail, because `NavDisplay` sees no change of scene to animate. The back gesture itself works. A scene of our own can add the preview later with a back handler of its own.
- Revisit when `navigation3-ui` and `adaptive-navigation3` for desktop pass the resize-then-back check in `docs/spec/SPIKE-RESULTS.md`; the Material scene would then replace ours.
- A Feature with another list-detail flow uses the same metadata. A scene that isn't list-detail goes to `NavDisplay`'s default.

## Amendment (2026-12-24): the bottom sheet, the app's second scene
- **`BottomSheetSceneStrategy` stands before the list-detail one.** An entry with the metadata `BottomSheet.metadata()` is
  a sheet over the entries below it, which the other strategies draw as if it weren't there. With nothing below, it is
  a screen.
- **The Composition root passes the sheet in,** as a `SheetFrame` around the design system's `ModalSheet`, so
  `core:navigation` still knows no Material. The sheet opens to its whole height, never halfway.
- **It passes the resize-then-back check** of the Context, in the strategy's own test and with the whole app in
  `AppNavigationTest`. `NavDisplay` keeps the first scene of an open sheet by its key, so a resize below changes nothing
  in it.
- **The sheet's own way out and the app's are one.** A swipe, Escape or a click beside it slides it away and then goes back,
  once. When the app closes it, the scene waits until the sheet has slid away.
