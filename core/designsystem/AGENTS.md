# core/designsystem/

The app's look and its adaptive building blocks. Every Feature's `presentation` uses it; it knows no Feature.

## Tokens first

- Colors, type and shapes come from `MaterialTheme` inside `AniKansoTheme`, spacing from `AniKansoTheme.spacing`, and
  the widths and corners screens share from `AniKansoTheme.sizes`.
  A Feature uses no literal color or `dp` where a token exists: add the token here instead.
- The theme follows the user's setting (`ThemeMode`); on Linux "system" falls back to light (ADR-0048).
- `ColorSource` holds the seeds. `CoverTheme(color)` draws a screen in a cover's colours, in the app's light, dark or
  Pure black mode (ADR-0074).

## Experimental APIs

Styles and `mediaQuery` are experimental; Grid and FlexBox are stable since CMP 1.13. Prefer wrapping what a Feature
needs in a stable composable here, so an API change touches one module; a Feature may still opt in where it needs to
(ADR-0014). A production app can confine them here with `anikanso.strictExperimentalApis=true` (`[AF-UI-01]`).

## Reuse before you build

- `adaptive/`: `DeviceTraits` (form factor, posture, pointer precision, keyboard) and `NavigationLayout`.
- `component/`: `AdaptiveNavigationScaffold` (bar or rail by width) with `NavigationLabel`s, `ScreenScaffold`,
  `ClickableSurface` (hover, focus, context menu), `Tooltip`, `WrappingRow`, `LabeledValues`, `AdaptiveGrid` (columns
  by width), `CenteredPane` (one column, at most 840 dp).
- `CoverImage` draws every picture from AniList: covers, banners, portraits and avatars. It picks the stored size, shows
  the colour while there is no picture, and blurs adult titles (ADR-0077). Never call Coil's `AsyncImage` in a Feature.
- `icon/AppIcons`: every icon, one entry per meaning, outlined or filled (`[AF-UI-04]`). Its KDoc says how to add one.
- `Hint` names an icon-led value, `ControlHint` an icon-only control: one text for the tooltip and the screen reader.
  `IconValue`, `StatTile` and `IconToggle` are built on them.
- `StateMessage` stands where content would be: an empty state, in its Feature's words. `core/ui`'s `LoadFailureMessage`
  and `LoadingMessage` are the failed load and the spinner. `Placeholder` is one block of a loading item, and
  `LoadMoreFailure` ends a list whose next page failed.
- `LoginCard` stands where a Guest would need a Viewer, `LapsedBanner` above a lapsed Viewer's Library.
- Mouse and keyboard count: hover, tooltips, context menus and focus are part of a component, not extras. The
  keyboard shortcuts live in `core/ui`, and the desktop menu bar shows the same ones.

## Previews and screenshots

- Every new or changed composable has `@FormFactorPreviews`: phone, foldable, tablet and desktop, light and dark,
  and a phone at 200% font size.
- Its Roborazzi test, with accessibility checks, is in `src/androidHostTest/`; the goldens are in `screenshots/`.
- Re-record with `./gradlew :core:designsystem:recordRoborazziAndroidHostTest`, then review the image diff.
- The Android skills `adaptive` and `edge-to-edge` know the platform APIs behind these.
