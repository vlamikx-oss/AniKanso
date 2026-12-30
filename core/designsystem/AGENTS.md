# core/designsystem/

The app's look and its adaptive building blocks. Every Feature's `presentation` uses it; it knows no Feature.

## Tokens first

- Colors, type and shapes come from `MaterialTheme` inside `AniKansoTheme`, spacing from `AniKansoTheme.spacing`, and
  shared widths and corners from `AniKansoTheme.sizes`. A Feature uses these, never literals, or adds a token here.
- The theme follows the user's setting (`ThemeMode`); on Linux "system" falls back to light (ADR-0048).
- `ColorSource` holds the seeds. `CoverTheme(color)` draws a screen in a cover's colours, in the app's light, dark or
  Pure black mode (ADR-0074). `BlockTheme` tells two blocks of one screen apart.

## Experimental APIs

Styles and `mediaQuery` are experimental; Grid and FlexBox are stable since CMP 1.13. Prefer wrapping what a Feature
needs in a stable composable here; it may still opt in (ADR-0014), unless `anikanso.strictExperimentalApis` is on.

## Reuse before you build

- `adaptive/`: `DeviceTraits` (form factor, posture, pointer precision, keyboard) and `NavigationLayout`.
- `component/`: `AdaptiveNavigationScaffold` (bar or rail by width) with `NavigationLabel`s, `ScreenScaffold`,
  `ClickableSurface` (hover, focus, context menu), `Tooltip`, `WrappingRow`, `LabeledValues`, `AdaptiveGrid` (columns
  by width), `ReorderableAdaptiveGrid`, `CenteredPane`, `ExpandButton`, `BannerFade`, the charts `VerticalBars`, `StackedBar`.
- `motion/`: `Appearing`, `Swapping`, `unfolding`, `movingItem`, `CoverFlight`; speeds from `MaterialTheme.motionScheme` (ADR-0080).
- `CoverImage` draws every picture from AniList: covers, banners, portraits and avatars. It picks the stored size, shows
  the colour while there is no picture, and blurs adult titles (ADR-0077). `PictureViewer` opens one. No `AsyncImage` in a Feature.
- `icon/AppIcons`: every icon, one entry per meaning, outlined or filled (`[AF-UI-04]`). Its KDoc says how to add one.
- `Hint` names an icon-led value, `ControlHint` an icon-only control: one text for the tooltip and the screen reader.
  `IconValue`, `StatTile`, `IconToggle` and `PillToggle` are built on them. Pull-to-refresh is `RefreshBox`, not Material's.
- One of a few options: `ChoiceChips`; filters: `FilterRow`, its chips and `GenreAndTagPicker`. A day: `DayPicker`.
  In place of a top bar: `SearchField`. A bottom sheet: `ModalSheet`. In place of content: `StateMessage`, `StatePage`,
  `Placeholder`, `LoadMoreFailure`, `LoginCard`, `LoginPage`, `LapsedBanner`, `core/ui`'s `LoadFailureMessage` and `LoadingMessage`.
- Mouse and keyboard count: hover, tooltips, context menus and focus are part of a component, not extras. The
  keyboard shortcuts live in `core/ui`, and the desktop menu bar shows the same ones.

## Previews and screenshots

- Every new or changed composable has `@FormFactorPreviews`, which cover sizes, dark and a 200% font.
- Its Roborazzi test, with accessibility checks, is in `src/androidHostTest/`; the goldens are in `screenshots/`.
- Re-record with `./gradlew :core:designsystem:recordRoborazziAndroidHostTest`, then review the image diff.
