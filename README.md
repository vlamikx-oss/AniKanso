# AniKanso


AniKanso is a free and open-source app for Android phones, foldables, tablets and Googlebooks, and for the Linux
desktop. It collects no data ([PRIVACY.md](PRIVACY.md)).


## Tech stack

One Kotlin code base, two targets: Android 12+ (phones, foldables, tablets, Googlebooks) and the Linux desktop on
the JVM. Every library is on its newest stable version, kept current by
template updates (`gradle/libs.versions.toml`) and, for what the template lacks, by Renovate
(`gradle/app.versions.toml`).

| Area | What the template uses |
| :--- | :--- |
| Language | Kotlin Multiplatform, coroutines and Flow, kotlinx.serialization, kotlinx.collections.immutable |
| UI | Compose Multiplatform, Material 3 and Material 3 adaptive, a token-based design system with MaterialKolor |
| Navigation | Navigation 3: `@Serializable` NavKeys, a list-detail scene, Android deep links, predictive back |
| Dependency injection | Metro, a compile-time Kotlin compiler plugin: no reflection, errors at build time |
| Networking | Ktor for REST and Apollo Kotlin for GraphQL, both on OkHttp; Coil 3 for images |
| Data | Room (KMP, bundled SQLite) as the offline cache, Paging 3 with a `RemoteMediator`, DataStore for settings |
| Logging | Kermit |
| Tests | kotlin-test, Turbine and hand-written fakes (no mocking libraries); headless Compose UI tests; Roborazzi screenshots on Robolectric with accessibility checks; Konsist architecture tests; a Maestro smoke test of the minified release on an emulator |
| Quality gates | ktlint (Spotless), detekt with Compose rules, Android Lint, Kover coverage, Dependency Analysis, module-graph-assert, REUSE |
| Build | Gradle with convention plugins in `build-logic/`, configuration cache, a JDK 25 toolchain, AGP 9, baseline profiles |
| CI and releases | GitHub Actions, Renovate, git-cliff changelogs, signed universal APK and AAB, `.deb`, `.rpm` and `.tar.gz`, a CycloneDX SBOM, build attestations, reproducible APKs |

## Architecture

The code is split into **Features**, vertical slices of the app, and **core** modules that every Feature shares. Each
Feature has four **Layers**, and checks in the build enforce which module may depend on which
([ADR-0058](docs/adr/0058-layer-dependency-rules.md)).

```mermaid
flowchart TB
    android["app/android<br/>Activity"] --> shared
    desktop["app/desktop<br/>main and packaging"] --> shared
    shared["app/shared<br/>Composition root: DI graph, navigation, desktop shell"]

    subgraph feature ["features/&lt;name&gt;"]
        direction TB
        presentation["presentation<br/>Screen, Route, ViewModel, Contract"]
        data["data<br/>repositories, DTOs, mappers (internal)"]
        domain["domain<br/>pure Kotlin models and interfaces"]
        api["api<br/>NavKeys, cross-Feature contracts"]
        presentation --> domain
        presentation --> api
        data --> domain
        data --> api
    end

    shared --> presentation
    shared --> data
    shared --> api
    presentation --> coreUi["core: designsystem, ui, navigation, resources"]
    data --> coreData["core: network, database, datastore"]
    domain --> common["core: common"]
```

- `domain` is pure Kotlin: no Compose, Android, Ktor, Room or DI framework. It declares interfaces; `data` implements
  them, and everything in `data` is `internal`.
- A Feature never sees another Feature's `domain`, `data` or `presentation`, only its `api`, so Features stay
  independent and navigate to each other by NavKey.
- Only `app/shared` sees every module. Metro collects each module's contributed bindings into one graph at compile
  time.

Data flows one way. A screen sends events; its ViewModel turns them into state; the database is the source the UI
reads, and the network only fills it:

```mermaid
flowchart LR
    screen["Screen<br/>stateless, previewable"] -- Event --> vm["ViewModel"]
    vm -- State --> screen
    vm -- SideEffect --> route["Route<br/>navigation, snackbars"]
    vm --> repo["Repository<br/>(data)"]
    repo -- Flow --> vm
    repo --> room[("Room")]
    room -- Flow --> repo
    mediator["RemoteMediator"] --> room
    mediator --> net["Ktor / Apollo"]
    repo --> mediator
```

- **Presentation:** MVI-lite, one ViewModel per screen with a Contract of State, Event and SideEffect. The Route
  connects the ViewModel to a stateless Screen, which previews, screenshot tests and UI tests render directly.
- **Offline first:** paged lists load through a `RemoteMediator` into Room, so the app shows what it has without a
  network. Errors are values (`Result` with an `AppError`), and cancellation is never swallowed.
- **Adaptive UI:** one code base lays out for phones, foldables, tablets and desktop windows: a navigation bar, rail or
  drawer by width, one or two panes, and hover, tooltips, context menus and keyboard shortcuts for mouse and keyboard.

**Rules with fixes.** Every architectural rule is a check, and each failure says what broke, where, how to fix it and
why, for a person and for an agent alike:

```
[AF-ARCH-10] class NoteRepositoryImpl in a data Layer isn't internal, at features/notes/data/src/commonMain/kotlin/
…/NoteRepositoryImpl.kt:31. Fix: make NoteRepositoryImpl internal; the graph still sees an internal
@ContributesBinding, and other modules use the domain's interface. Why: docs/adr/0058-layer-dependency-rules.md
```

[docs/RULES.md](docs/RULES.md) lists every rule, [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) explains the code in more
depth, and [docs/adr/](docs/adr/) records each decision.

## Install

**Android** (8.0 or later): the APK of a [release](../../releases). Every release file is attested by GitHub Actions: `gh attestation verify <file> --repo
<owner>/<repository>` shows it was built from this repository's source.

**Linux** (x64): each [release](../../releases) has a `.deb`, an `.rpm` and a `.tar.gz`.

```sh
sudo apt install ./<file>.deb        # Debian, Ubuntu
sudo dnf install ./<file>.rpm        # Fedora
```

Both put the app in `/opt/anikanso` and add it to the launcher. The `.tar.gz` unpacks anywhere and runs from
`AniKanso/bin/AniKanso`; [docs/RELEASING.md](docs/RELEASING.md#desktop-packages) shows how to give it a launcher
entry, and which libraries a minimal system needs.

### Known limits on the Linux desktop

Most of these come from Compose Multiplatform on Linux, and all are accepted for now (ADR-0048):

- **No screen reader.** Compose Desktop exposes accessibility on Windows and macOS only, so Orca can't read the app.
- **The system dark theme is unreliable.** The app often can't read it, so "System" falls back to light. Choose Light
  or Dark in the app's settings instead.
- **No deep links.** The packages can't register the app's link scheme, so links open the app on Android only.
- **Nothing happens with the window closed.** The app syncs and notifies only while it runs, minimised or not (ADR-0071).
- **XWayland.** On a Wayland desktop the window runs through XWayland, as an X11 window, not as a native Wayland one.

## Build

You need JDK 25 and the Android SDK (`ANDROID_HOME`, or `sdk.dir` in `local.properties`). Gradle downloads the rest.

```sh
./gradlew :app:desktop:run             # the desktop app
./gradlew :app:android:installDebug    # the Android app, on the connected device or emulator
./gradlew ciCheck                      # every check CI runs on a pull request
```

`:app:desktop:run` is an app of its own, with its own files, login and window, so it never touches the data of an
installed AniKanso. Android's debug build is one too.

[docs/CI.md](docs/CI.md) explains the checks and how to run each CI job locally; [docs/RELEASING.md](docs/RELEASING.md)
explains releases, [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) the code.

**Coding agents** start at [AGENTS.md](AGENTS.md), the one context file for every agent, and find the project's skills
in `.agents/skills/`. Use whichever agent you like, or none.

## Contribute

Contributions are welcome, from first-timers too: read [CONTRIBUTING.md](CONTRIBUTING.md) and the
[Code of Conduct](CODE_OF_CONDUCT.md). Where to ask for help: [SUPPORT.md](SUPPORT.md). Report security issues
privately, as [SECURITY.md](SECURITY.md) explains, never in a public issue.

**Repository owners:** turn on **private vulnerability reporting** (Settings → Advanced Security), which
SECURITY.md relies on, and **reported content** for collaborators and prior contributors (Settings → Moderation
options), which the Code of Conduct relies on. GitHub offers reported content only for repositories that an
organization owns, so put the repository in a (free) organization.
[docs/CI.md](docs/CI.md#setting-up-a-repository) lists the other settings.

## License

The license is in [LICENSE](LICENSE). Every file states its own license and copyright, in an SPDX header or in
[REUSE.toml](REUSE.toml), as the [REUSE specification](https://reuse.software/) asks; `scripts/ci/reuse-lint.sh`
checks it. The Code of Conduct is the Contributor Covenant, CC BY-SA 4.0; the Gradle wrapper and the Material Symbols
icons are Apache-2.0. The license texts are in [LICENSES/](LICENSES).

## Acknowledgements

Thanks to [Axel](https://github.com/axiel7) and the contributors of [AniHyou](https://github.com/axiel7/AniHyou-android),
the AniList client that inspired this app.
