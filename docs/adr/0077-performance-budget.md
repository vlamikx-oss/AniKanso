# 0077. The performance budget: startup, profiles, images, a blur on minSdk 31 and a desktop AOT cache

Status: accepted (2026-12-19), amended 2026-12-19 by ADR-0078 and on 2026-12-20 and 2026-12-24 (below)

## Context
The brief promises "a simpler, faster AniList client". Nothing in the template measures or holds that:
- `:baselineprofile` records a cold start only, and the committed profiles name a Feature that no longer exists.
- `StartupBenchmark` has no threshold and nothing runs it. Nothing calls `reportFullyDrawn`.
- `ciDesktopSmoke` waits for any first frame and times nothing.
- Coil runs on its defaults. On the JVM those put the disk cache in `/tmp/coil3_disk_cache`, which every Coil app
  shares and a reboot wipes.
- Nothing enforces ADR-0052's immutable State.
- The adult-cover blur of the Settings ticket was to load a tiny image and scale it up, because Compose's blur needs
  Android 12.

The owner has one Android phone, a Galaxy S25+ (a flagship), and no Linux machine. The desktop is measured on CI's
Ubuntu runner.

AniList stores images at these sizes:
- covers at 100, 230 and 460 px wide (`medium`, `large`, `extraLarge`);
- characters, staff and avatars at 100 and 230 px;
- the banner at one size, 1900 × 400 px, about 164 KB.

## Decision

### Startup
- **Home drawn** is the first frame of Home that shows its first state read from Room:
  - the Continue list, its empty state, or a Guest's login card;
  - it never waits for the network or for images.

  Android reports it with `ReportDrawnWhen`; the desktop times it from process start. Only cold starts have a budget.
- **Android: median ≤ 500 ms on the Galaxy S25+**, Home drawn over ten cold starts. That leaves a mid-range phone near
  1 s.
  - `scripts/measure-startup.sh` measures the release-candidate APK, logged in with a real Library. It runs
    `am force-stop` and `am start -W` ten times and reads logcat's "Fully drawn".
  - It is a step of `docs/RELEASING.md`. A release over budget doesn't ship.
  - The Offline sample isn't timed: its Room is in memory and fills through a Sync after start.
- **Desktop: median ≤ 1.5 s on CI's Ubuntu runner**, Home drawn over five launches, with the AOT cache below.
  - `ciDesktopSmoke` measures it, and waits for Home drawn instead of any first frame.
  - A pull request shows the median in the job summary and never fails on time: shared runners vary by about a third.
  - `ciRelease` fails over budget with an `[AF-RELEASE-…]` error.
- **No frame-time budget for scrolling in v1.** Jank is fixed when it's seen, with the `jetpack-compose-performance`
  skill. Lazy lists keep Compose's default prefetch; `LazyLayoutCacheWindow` is tuned only against a trace.

### Baseline profiles
- **Five journeys** replace the cold start alone:
  1. a cold start to Home drawn, the only journey in the startup profile;
  2. Library: the Watching tab scrolled about three screens, two other status tabs, then Manga;
  3. Media details opened from a Library row, scrolled to its last row, then back;
  4. the edit-entry sheet opened, +1, a score change, closed;
  5. Discover: a row scrolled, its Chart opened and a page scrolled, back, a search typed.
- **They run on the Offline sample.** It is deterministic, needs no account and never meets the rate limit.
  - What it doesn't record: Apollo, Ktor, image decoding and the file-backed Room open. Those run off the main thread.
  - `core:sample`'s Library holds at least 60 Watching anime, and Discover's rows fill a screen.
- **They're regenerated on the S25+ as a release step.**
  - `ciRelease` refuses a profile that names a class under `dev/vlamikx/anikanso/` that the build no longer has
    (`[AF-RELEASE-…]`).
  - Pull request CI doesn't check it, so a refactor never needs a phone.

### The desktop AOT cache
- **Compose Multiplatform's AOT cache.** The release build type sets `aot { mode = AotMode.AotPrebuild }` (1.13.0,
  JDK 25), and packaging trains the cache by running the packaged app once.
- **The training run.** When the app sees `compose.aot.training-run`, it behaves as with `--smoke-test`:
  - throwaway `AppDirs`;
  - no network request;
  - exit 0 after Home drawn.
- **xvfb.** Gradle's packaging runs under xvfb on CI, set up in a `ci*` task or `scripts/ci/` (`[AF-CI-01]`).
- **A refused cache fails.** `ciDesktopSmoke` starts the app with `-XX:AOTMode=on`, so a cache the JVM refuses (a
  changed JAR, a stripped timestamp) fails the smoke test instead of being skipped quietly.
- **What's known about the gain.** JetBrains measured a demo app's cold start: 1.36 s to 0.65 s on Windows, 2.0 s to
  0.42 s on macOS. Linux wasn't measured. Without a mode, the package ships without even the JDK's base CDS archive.

### Images
- **The size each surface loads.** The one cover component picks the smallest stored size at least as wide as the
  drawn width in pixels, or the largest when none is. So cards store `extraLarge` beside `medium` and `large`.
  - On a phone at 2.625×:
    - Compact and Standard covers and the avatars load `large`;
    - Airs today, the posters and the hero cover load `extraLarge`;
    - person portraits load `large`, the largest there is.
  - On a 1× desktop, Compact and Standard covers load `medium`.
  - Coil decodes at the drawn size.
- **Placeholder.**
  - `coverImage.color` fills the image's shape, for covers and banners.
  - Images with no colour (characters, staff, avatars and some media) get `surfaceContainerHighest`.
  - A failed load keeps the placeholder.
  - Coil's crossfade applies only to loads that didn't come from its memory cache.
- **Caches.**
  - Coil's default sizes stay: memory as Coil sets it, and the disk at 2% of free space, between 10 and 250 MB.
  - The desktop's disk cache moves to `AppDirs.cache/images`.
  - Nothing is prefetched. A cover is kept once it's been seen; offline, an unseen one shows its colour.

### The adult-cover blur
- **minSdk 31.** `android-minSdk` rises from 26 to 31 (Android 12), a product floor for the blur. Android 8–11 can't
  install v1.
- **`Modifier.blur(radius)`.** The cover component blurs with it, which works on Android 12+ (RenderEffect) and on the
  desktop (Skia).
  - The radius is a quarter of the image's shorter side: about 10 dp on Compact covers, 18 dp on Standard, 30 dp on
    the hero and 50 dp on the banner.
  - The blur is clipped to the image's shape.
  - The image loads at its normal size, so revealing the hero is instant. The banner blurs the same way.
- **`BlurRadiusSpec` later.** When Compose Multiplatform implements `BlurRadiusSpec` on Skiko (CMP-10799), the one call
  becomes `Modifier.blur(BlurRadiusSpec.uniform(…))`. Not before: in common code today it would draw the content sharp
  on the desktop.
- **No large icon on adult notifications.** While the blur is on, an adult title's Android notification has no large
  icon. A notification's icon is a bitmap that `Modifier.blur` can't reach. The desktop's notifications carry no cover.

### The cover scheme
- **Built from Room.** Media details builds its TonalSpot scheme from the card's `coverImage.color` in Room, so its
  first frame is already themed. An anilist.co link opened before any card exists starts in the app's scheme.
- **Cached in memory.** Schemes are held in a process-wide LRU in `core:designsystem`:
  - 32 entries, keyed by colour, dark mode and Pure black;
  - never written to disk.

### UI-model stability
- **A stability configuration file.** One file, applied by build-logic to every Compose module, declares these stable:
  - `dev.vlamikx.anikanso.core.model.**`;
  - `kotlin.time.Instant`;
  - kotlinx-datetime's date types.

  `core:model` is compiled without Compose and gets no Compose artifact.
- **ADR-0052 stays, and a check enforces it.** A Konsist rule (`[AF-UI-…]`) requires that a Contract's State is
  `@Immutable` and that its collection properties are `ImmutableList`, `ImmutableSet` or `ImmutableMap`.

## Consequences
- **Amended ADRs:**
  - ADR-0004: minSdk also has a product floor.
  - ADR-0026: the image loader's desktop folder and the cover component.
  - ADR-0034: the journeys, their data and their freshness.
  - ADR-0047: the AOT cache in packaging.
  - ADR-0052: the stability configuration and the Konsist rule.
  - ADR-0074: dynamic colour on every Android device, and the cover scheme's cache.
- **Android 8–11 code goes.** With minSdk 31, Settings' Wallpaper swatch and "Open AniList links here" are plain
  Android features, and their Android 8–11 fallbacks go. Lint's `ObsoleteSdkInt` flags every dead version check
  (ADR-0004).
- **`docs/RELEASING.md` gains two steps,** the startup measurement and the profile regeneration, and its journey text
  is corrected.
- **A larger, slower desktop package build.** The desktop package grows by the cache, tens of MB, and packaging on CI
  gets slower by a training run.
- **No dependency is added.**
- **Rejected:**
  - Jetpack's `BlurRadiusSpec` now: there's no blur before Android 12, and none on the desktop in Compose Multiplatform
    1.13.
  - Haze: a new dependency, and before Android 12 an experimental RenderScript path that may trail a frame.
  - A tiny-decode blur: minSdk 31 makes it unnecessary.
  - androidx.tracing 2.0: no budget needs it yet.
  - `runtime-annotation`'s `@Immutable` on `core:model`: it puts a Compose artifact in the module every domain
    imports.
  - A check over the Compose compiler's reports, or skydoves' compose-stability-analyzer (0.x, no build for Kotlin
    2.5.0): Google's guidance advises against requiring every composable to be skippable.
  - A rented mid-range phone in Firebase Test Lab: an account and an outside service for one number.
  - AppCDS:
    - it's slower than the AOT cache;
    - an archive created on first launch can't be written into `/opt`.

## Amendment (2026-12-19): ADR-0078
- **One live launch.** After the five timed launches, `ciDesktopSmoke` starts the packaged app once more, in a live
  mode. After Home drawn, it loads Discover's first Chart page from AniList, then exits.
  - This is the only test that sends a request through the shipped runtime: its TLS, OkHttp and Apollo.
  - It fails `[AF-RELEASE-06]` when the request can't complete for a reason in the app.
- **Two runs stay offline.** `--smoke-test` and the AOT training run still make no request, so the timed launches
  measure Home drawn alone.
- **Outages.** Like the Android smoke test (ADR-0060), it's skipped with a warning while AniList isn't answering, except
  in `ciRelease`.
- **When it arrives.** Discover's issue adds it.

## Amendment (2026-12-20): profiles, Home drawn and timestamps
- **Which build records the profiles.** The non-minified release build with the Offline sample switched on, whose
  journeys wait on test tags. `ciRelease` still refuses the sample in a release (`[AF-RELEASE-07]`), and the profiles
  it records apply to the real release because both builds have the same classes.
- **The desktop's Home drawn** is timed in the desktop shell from the operating system's process start. The shell logs
  `anikanso: smoke test: Home drawn in ‹n› ms`, which `desktop-smoke.sh` reads.
- **The packages keep their timestamps.** A JAR whose timestamp changes invalidates the AOT cache. Desktop packages
  aren't checked for reproducibility (ADR-0045), so the `.tar.gz`, `.deb` and `.rpm` keep them. `ciRelease` starts
  each package once with `-XX:AOTMode=on`.
- **Rule ids.** The desktop budget is `[AF-RELEASE-10]`, and the stale-profile check is `[AF-RELEASE-11]`.

## Amendment (2026-12-24): how the packages keep the timestamps, and what the cache brings
- **One fixed timestamp.** `jpackage` doesn't keep timestamps: it copies the app folder into the `.deb` and the `.rpm`,
  and the copies are as old as the build. The JVM then refused the cache in both, so an installed app would have
  started without it, with nothing but a warning in its output.
  - Packaging now gives every file of the app folder the date 2020-01-01 before the training run.
  - `dpkg-deb` and `rpmbuild` set each newer timestamp back to that date, which `SOURCE_DATE_EPOCH` tells them.
  - The Compose plugin passes no environment to `jpackage`. So the two package tasks run a small script that sets it
    and starts the real `jpackage`.
  - The `.tar.gz` keeps the timestamps as they are.
- **Only a release is checked for this.** `ciRelease` starts the app from each package, unpacked. A pull request builds
  no packages, so there `ciDesktopSmoke` starts the app folder alone.
- **The display.** `scripts/ci/gradle-with-display.sh` runs Gradle under xvfb, in a D-Bus session of its own, so the
  training run never meets the user's keyring. Without a display, packaging stops with a message that names it.
- **Timed alone.** In the same build, `ciDesktopSmoke` runs after the Android app and the packages are built, so a
  compiler next to it can't make a release miss the budget.
- **What it brings.** In an Ubuntu 26.04 container with four processors, Home is drawn in a median of 630 ms with the
  cache and 2,030 ms without it. The app folder is 256 MB, and the cache is 70 MB of it.
- **Rejected:**
  - Setting the timestamps again when the package is installed: it needs jpackage's own install scripts replaced, and
    an unpacked package would still start without the cache.
  - Building the `.deb` and the `.rpm` again from the first ones, with the timestamps restored: RPM has no tool for it.
  - Our own `jpackage` tasks in place of the plugin's: they would repeat all of its options.
