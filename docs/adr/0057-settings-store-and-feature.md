# 0057. Typed settings in `core:datastore`, and the theme in a `settings` Feature

Status: accepted (2026-11-21), by ticket 09. It shapes `core:datastore` (ADR-0008), adds the `settings` Feature, and adds `activity-compose` to `core:designsystem`'s Android dependencies (§3). The owner accepted it on 2026-11-21. Amended 2026-12-12 by ADR-0067, amended 2026-12-13 by ADR-0069, amended 2026-12-19 by the Settings ticket (below) and on 2026-12-20 (below).

## Context
Ticket 09 lets the user pick light, dark or the system's theme, and keeps the pick across restarts on Android and desktop. ADR-0008 chose DataStore Preferences and put the desktop file in the per-user config folder. It didn't say what `core:datastore` exposes, where the theme setting and its screen live, or how the theme reaches the design system. The rules of §3 constrain all three: `core:datastore` may not see the design system, a `domain` may not see Compose, and the design system may not see any Feature.

## Decision
- **One store, typed settings.** `core:datastore` gives the graph one `SettingsStore` over one Preferences file. Whoever keeps a setting declares a `Setting<T>`: a name, a default, and how the value is written as a string and read back. The store hands out `Flow<T>` and a `set` that returns a `Result` failing with `AppError.Unknown`.
- **Stored names are a contract.** A setting is written under names of its own, never a Kotlin enum's names, so a rename can't lose what users picked. A string the app doesn't know, which a newer version could have written, reads as the default. So does a file that can't be read, which is read again every second until it can be, and a corrupt file is replaced with an empty one, so the app always starts.
- **The file.** On Android it is `files/datastore/settings.preferences_pb`, where DataStore's Android helpers put one too. On desktop it is `settings.preferences_pb` in `AppDirs.config`. `PlatformDataStoreBindings` (an `expect object`) only picks the path, the same seam as the database's (ADR-0053). The offline sample shares the file with the live app, because settings aren't sample data.
- **The theme is a Feature.** `features:settings` has the four Layers. Its `domain` has `ThemeSetting` and `SettingsRepository`. Its Presentation layer has the settings screen, the second top-level destination after the characters. The Composition root reads the repository, maps `ThemeSetting` to the design system's `ThemeMode`, and draws nothing until the first read, so the app never shows in the wrong theme first.
- **A screen with no side effects says so.** The settings screen tells its UI nothing once, so its ViewModel's side effect type is `Nothing` and its Route collects none. §7's "one `CollectSideEffects` per Route", and the planned rule `[AF-UI-02]`, apply to a ViewModel whose side effect type isn't `Nothing`.
- **Android's system bars follow the app's theme.** `AniKansoTheme` calls `enableEdgeToEdge()` again with the app's light or dark, through `activity-compose` in `core:designsystem`'s Android source set. Otherwise a dark pick on a light phone leaves dark status-bar icons on a dark app.
- **Tests** use `InMemorySettingsFile` from `core:testing`: a real DataStore file on Okio's `FakeFileSystem`, which a test can close and open again to stand for a restart.

## Consequences
- Ticket 24 keeps the window placement through the same store, with settings declared in `app:shared/jvmMain`. A number is written as a string until a setting needs another Preferences type.
- `ThemeSetting` and `ThemeMode` are two enums with the same three values, and a fourth would need a line in the mapping. That is the price of keeping `domain` free of Compose.
- Two desktop instances of the app would open the file twice. ADR-0050 has no single-instance handling, so this is accepted.

## Amendment (2026-12-19): Settings
The Settings ticket fills the screen that Profile's gear opens (ADR-0067).
- **What it holds.** Settings (kept on the device) and Viewer options (saved in the Viewer's AniList account), as the
  glossary defines them. The sections are Account, Appearance, Notifications, General and About.
  - Viewer options are written through `auth:api`'s `ViewerOptions`, online-only (ADR-0066).
  - Settings are written through the store this ADR describes.
- **Who reads which Setting.**
  - Beside the theme, `settings` keeps the colour (Wallpaper on Android 12+, the AniKanso seed, or one of eight
    accents, ADR-0074) and "Pure black" internal. The Composition root reads them.
  - `settings:api` carries the Settings other Features read: the list layout, the voice-actor language, the two
    notification switches and "Blur adult covers".
- **Side effects.** The screen now has side effects: a snackbar when a Viewer option fails to save, opening links and
  system pages, and copying the version. Its ViewModel's side effect type is no longer `Nothing`. The rule that a
  screen with no side effects says so stands, but this screen is no longer its example.
- **Licences.** About's "Licences" row opens `LicencesKey` (ADR-0076).

## Amendment (2026-12-20): the permission flag and Feature-own Settings
- **`settings:api` also carries** whether the notification permission was asked. A new login doesn't ask again.
- **Feature-own Settings share the store.** `library` keeps the type, each type's last tab and the sort, and
  `discover` its Anime/Manga switch, as keys of their own in the same settings DataStore. They aren't in
  `settings:api`, since no other Feature reads them.
