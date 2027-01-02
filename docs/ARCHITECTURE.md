# Architecture

An overview of how the app is put together, and where to look next. Every decision has an ADR in
[adr/](adr/); the words are defined in [GLOSSARY.md](../GLOSSARY.md); every rule a check enforces is in
[RULES.md](RULES.md).

## Targets

One Kotlin Multiplatform code base with two targets: Android (phones, foldables, tablets, Googlebooks) and the JVM,
for the Linux desktop (ADR-0003, ADR-0041). Shared code is in `commonMain` and portable (ADR-0042). Common tests run
on the JVM; Android host tests are opt-in, for screenshots and Android-specific code (ADR-0044).

## Modules

```
app/android    app/desktop          entry points: Activity, main() and packaging
      \            /
       app/shared                    the Composition root: the graph, the navigation, the desktop shell
      /     |     \
features/<name>/{api,domain,data,presentation,testing}
      \     |     /
core/{common,model,navigation,network,database,datastore,designsystem,ui,resources,sample,testing}
```

The Layer rules also name `core:di`, which doesn't exist yet: it is created when the first DI qualifier needs it
(ADR-0051).

- **Features** are vertical slices, each split into four Layers (ADR-0013, ADR-0058). `domain` is pure Kotlin and
  declares interfaces; `data` implements them; `presentation` holds the screens; `api` holds the NavKeys that other
  Features navigate with, and the contracts they call, such as `DeviceSettings`. A Feature never sees another Feature's
  `domain`, `data` or `presentation`. A fifth module, `testing`, holds the fakes of an `api` that other modules' tests
  need (ADR-0078).
- **core** modules serve every Feature and never depend on one. Which core module may see which is the Layer table
  of ADR-0058, enforced by `assertModuleGraph` (`[AF-ARCH-06]`, `[AF-ARCH-07]`).
- **`core/model`** holds the values the Features and other core modules share, and the picks of the title and the name a
  screen shows (`shownIn`, `nameIn`). It has no Compose: `config/compose/stability.conf` tells every Compose module that
  its types are stable (ADR-0077).
- **`core/sample`** holds the Offline sample's invented titles, people, Viewer and Library, with times that follow the
  clock (ADR-0070). Only the sample remote data sources of the `data` Layers and the Composition root read it
  (`[AF-ARCH-17]`).
- **The Composition root**, `app/shared`, is the one module that sees every Feature. It builds the dependency graph,
  the navigation and the image loader, and holds the desktop shell (ADR-0050).

## Dependency injection

Metro, at compile time (ADR-0030, ADR-0051). The app has one scope, `AppScope`. Modules contribute bindings with
`@ContributesTo`, `@ContributesBinding` and `@ContributesIntoSet`; each platform's `AppGraph` in `app/shared` collects
them. ViewModels are injected with `metroViewModel()`. Metro is a compiler plugin, so it moves with Kotlin.

## Navigation

Navigation 3 (`core/navigation`). A destination is a `@Serializable` NavKey in a Feature's `api`; its
`SerializersModule` registers it, which the desktop app needs to save the back stack (`[AF-NAV-01]`). Each Feature's
`EntryInstaller` adds its entries.

Home, Library, Discover and Profile are the destinations of the navigation bar or rail, and each keeps a back stack of
its own (`Navigator`). Picking the current one again closes everything above its first screen. Back on the first screen
of another destination leads to Home, and back there leaves the app. A deep link opens on the current back stack, or
above Home when it starts the app.

A list and its detail share one scene that shows one or two panes by width (ADR-0055). On Android, `@SerialName`
doubles as the deep link (ADR-0033). `AniListLinks.kt` in `app/shared` turns anilist.co's links into ours, for the links
other Android apps open and for those in descriptions on both platforms (ADR-0067).

## Presentation

MVI-lite: one ViewModel per entry with a Contract of State, Event and SideEffect (ADR-0011, ADR-0052). The Route
connects the ViewModel to a stateless Screen, which previews, screenshot tests and UI tests render directly. Paged
lists keep `PagingData` out of the State (ADR-0054).

## Data

- **Network:** Apollo talks to AniList's GraphQL API. Ktor only loads pictures, for Coil. Both run on OkHttp
  (ADR-0031). AniList's schema and the card fragments are in `core/network`; each `data` Layer adds its own
  operations.
  A release and a weekly CI run check every operation against AniList's live schema (`[AF-RELEASE-08]`). The weekly
  run checks AnimeThemes.moe's too.
- **Rate limit:** every AniList request passes one throttle in `core/network`, which waits when the budget is spent and
  sends what a person waits for before background work (ADR-0073). It also waits out a 429, and pauses background
  work while AniList isn't answering. Identical queries in flight share one request. Each operation has one top-level
  field (`[AF-NET-01]`).
- **Theme songs:** a second Apollo client asks AnimeThemes.moe for the openings and endings of an anime, by its AniList
  id. It has a schema, operations and a limiter of its own, and never sends the token (ADR-0079).
- **Token:** `core/network` asks a `TokenSource` for the Viewer's token and sends it to AniList only.
  The `auth` Feature keeps it in a session file of its own, encrypted on Android, and in the keyring on the desktop. A
  desktop without a keyring keeps it in the file, readable by its owner alone. The `Session` is worked out from it.
  Android backs up the settings file and nothing else (ADR-0069).
  A login on Android opens AniList's page in a Custom Tab, and `LoginRedirectActivity` takes the redirect with the token.
  On the desktop the user pastes the token from AniList's page.
- **Time:** the clock and the time zone are injected, and only the Composition root reads the system's
  (`[AF-ARCH-15]`, ADR-0078).
- **Offline sample:** `-Panikanso.sample.offline=true` swaps each `data` Layer's Apollo remote data source for its
  sample one, and everything above it runs for real. Both Apollo clients then refuse every request (`[AF-NET-02]`), and
  `ciRelease` refuses the switch (`[AF-RELEASE-07]`, ADR-0070).
- **Persistence:** one Room database in `core/database`, the cache the UI reads from (ADR-0007, ADR-0053). It
  migrates from 0.1.0 on, never destructively (ADR-0078). Paged lists load through a `RemoteMediator` into Room
  (ADR-0054). Settings are in one DataStore file (ADR-0008, ADR-0057).
- **Sync:** each Feature that keeps something of the Viewer's contributes a `SyncStep`. `SyncRunner`, in the Composition
  root, runs them in order, one Sync at a time and only while a Viewer is logged in. A screen starts one, and reads how
  the last one went, through `Sync` in `core/common` (ADR-0067, ADR-0072).
  `SyncTriggers`, beside it, starts the ones nobody asks for: at launch, on returning to the app, after 6 hours on the
  desktop, and when the network returns after a failed one (ADR-0071, ADR-0072).
  A logout ends each `ViewerWork`, such as the running Sync, and then wipes the Viewer's data (ADR-0069).
  `BackgroundWork` runs the first Sync after a login. It also starts and stops each `BackgroundJob` with the Session
  (ADR-0069). On Android, `SyncJob` is one: it syncs every 6 hours through WorkManager, whose workers the dependency
  graph makes (ADR-0072).
- **Connectivity:** `Connectivity` in `core/common` says whether there is a network. Android tells it; the desktop works
  it out from its own requests, and tries to connect to AniList while offline (ADR-0071).
- **The Viewer:** the first of these steps keeps the `viewer` row, which holds their Viewer options. Every `data` Layer
  reads those from the database, for its screens to follow in titles, names, scores and adult content.
- **The Library:** the next step fetches the entries that changed, usually with one request. After a login, when a
  person syncs and once a day it fetches the whole Library instead, and only that removes the entries AniList no longer
  has. It stores the titles and the synonyms folded as well, without case and accents, for the search (ADR-0072).
- **The airing schedule:** the step after it stores when the Library's airing anime have episodes, from today to a week
  ahead. `storedAiring` in `core/database` tells every `data` Layer how many have aired by now, so a title has a new
  episode the moment it airs, without a request (ADR-0072, ADR-0075). `AiringEpisodes` in `library`'s `api` gives
  those episodes with what their Library entry says.
- **Notifications:** the step after the airing schedule's posts an Airing notification for each episode that aired since
  the last run, from what the device has stored. `PostAiringNotificationsUseCase`, in `notifications`' `domain`, decides
  who gets one. It reads the episodes and the switch through ports that the Composition root binds to `library`'s and
  `settings`' `api`. A login, and turning the switch on, start anew from that moment (ADR-0075).
  `notifications` posts through `SystemNotifier`, in its `api`, and no other Feature posts. On Android
  `AndroidNotifier`, in the Composition root, posts them on a channel and in a group for each kind, and a tap is a deep
  link. On the desktop `DesktopNotifier` posts them over D-Bus, and a click opens the same screen in the window. The
  Offline sample posts nothing. After the first Sync that follows a login, Android 13 and later
  ask for the permission, once. A logout takes every notification back.
- **The Outbox:** an edit of the Library is on the device at once and waits in `library`'s Outbox, whose flush sends it
  (ADR-0066). `SyncTriggers` starts one 3 seconds after the last edit, when the app goes to the background and when the
  network returns; every Sync starts with one. On Android `OutboxJob` sends what the app couldn't, and the desktop app
  takes up to 5 seconds for it once its window is closed (ADR-0071, ADR-0072).
- **Messages:** every snackbar goes through `AppMessages` in `core/ui`. The Composition root shows them one after another
  over every screen, and drops them while no window is visible. A Feature that has something to say without a screen
  contributes a `MessageSource`: `library`'s tells what became of the edits that lost to a change made elsewhere
  (ADR-0066). `SyncRunner` says why a Sync that a person asked for failed (ADR-0072).
- **Errors:** repositories return `Result` with an `AppError`; cancellation is never swallowed (ADR-0059).
  `core/ui`'s `LoadFailure` turns the error into one of the three reasons a screen gives. Its `LoadingMessage` counts down
  while AniList asks the app to wait (ADR-0073).
- **Images:** Coil, on the shared Ktor client, set up in the Composition root (ADR-0026). `CoverImage` in
  `core/designsystem` draws every one of them (ADR-0077).

## UI and the desktop

`core/designsystem` holds the theme, the tokens and the adaptive components, which wrap the four experimental Compose
APIs so that Features rarely need them (ADR-0014, ADR-0056). `core/ui` holds the media UI that several Features share,
such as the Library rows `StandardItem` and `CompactItem`, and the scores in it follow the one score rule in
`core/model`. Layouts adapt by window size, posture and input: a navigation bar, rail or drawer, and hover, tooltips,
context menus and keyboard shortcuts for mouse and keyboard. The desktop shell remembers the window's size and
position and has a menu bar with the same shortcuts.

The desktop app runs as one instance: before it opens the database, it takes its name on the session bus. Another launch
finds the name taken, has the open window come to the front and ends. `SessionBus` in `app/shared` is the one connection
for that and for the notifications. Without a bus, and in the Offline sample, the app has neither. `DesktopApp` gives the
packaged app and a debug run their own name and folders (ADR-0071). The desktop's known limits are in the README (ADR-0048).

## Quality

`./gradlew ciCheck` runs everything a pull request needs: the tests, screenshots with accessibility checks, ktlint,
detekt, Android Lint, Konsist source rules, the module graph rules, the string and locale checks, the coverage gate
and the rules index. Each custom check prints its rule ID and fix (ADR-0035). [CI.md](CI.md) lists the jobs.

## Adaptation points

Things AniKanso leaves out on purpose, and how to add them:

- **A normalized cache:** Room is the only cache, and Apollo runs without one (ADR-0065). Adding one takes a new ADR
  and a dependency.
- **Crash reports:** the app collects nothing (ADR-0018). To add reports, use ACRA with a dialog, so the user sends
  each one: add it in `app/android` only, initialize it in `AniKansoApplication`, send by email or to your own
  server, and update `PRIVACY.md` and the store listing. The desktop app would need its own handler.
- **ABI splits:** the APK is universal (`docs/RELEASING.md`), which is what source-building stores and the
  reproducible-build check expect. Splitting by ABI needs a `splits { abi { … } }` block in `app/android`, a version code per ABI (which the
  formula of ADR-0022 doesn't allow), and changes to `scripts/ci/publish-release.sh`, which publishes what
  `ciRelease` writes.
- **Releases, stores and desktop packages:** [RELEASING.md](RELEASING.md#adaptation-points).
- **Another forge:** [CI.md](CI.md#porting-to-another-forge). **Template updates:**
  [TEMPLATE-UPDATES.md](TEMPLATE-UPDATES.md). **Translations:** [TRANSLATING.md](TRANSLATING.md).
