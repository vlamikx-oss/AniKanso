# 0078. Tests on fakes and real Room, a virtual clock, and migrations from 0.1.0

Status: accepted (2026-12-19), amended 2026-12-22 (below)

## Context
- **Device-only state.** Room is the only cache (ADR-0065). Two things in it can't be fetched again from AniList:
  - Pending edits not yet sent (ADR-0066);
  - the `notification_state` row (ADR-0075).

  The session token and Settings live outside Room.
- **The schema today.** v1 ships as 0.1.0 on GitHub Releases. `AppDatabase` is at version 1, and no schema file is
  committed yet. Room 3 refuses to open a database whose schema changed at the same `version`, whatever destructive
  fallback is set.
- **What needs testing.** The Outbox, the delta walk and the full fetch, the one throttle, the airing due rule and the
  Inbox all depend on the time and on AniList's answers. Those answers include 429s, outages and three kinds of HTTP
  400. Nothing in the code reads the clock yet.
- **Where fakes go.** `[AF-TEST-01]` puts shared fakes in `core:testing`, which can't depend on a Feature. But
  `SystemNotifier` and `ViewerOptions` are Feature contracts.
- **WorkManager.** On Android it runs the Sync, the Outbox's flush and the airing job (ADR-0072, ADR-0075).
- **The blur.** The adult-cover blur (ADR-0077) can only be seen with a real image, drawn by a renderer that supports
  RenderEffects. The Offline sample has no images.

## Decision

### Migrations
- **Every release migrates, from 0.1.0.**
  - No build, release or debug, has a destructive fallback.
  - No release is a GitHub pre-release.
- **Before and after 0.1.0.**
  - 0.1.0 ships schema version 1. Until `v0.1.0` is tagged, version 1's file is regenerated as entities change, and a
    developer's install clears its data.
  - After the tag, every entity change raises `version`. It adds an `AutoMigration`, or a hand-written `Migration` for
    a rename or a split. A release may carry several versions, migrated in a chain.
- **Released schema files are frozen.**
  - `[AF-DB-02]`, in `ciCheck`, fails when a file under `core/database/schemas/` differs from the newest `v*` tag's
    copy. Its message says to raise the version instead.
  - The task fetches the tag itself, because `verify` checks out shallow. It passes until the first tag exists.
- **One `MigrationTest`, in `core:database`'s `jvmTest`.** It runs on a temporary file database with the bundled
  driver, because Room 3's `MigrationTestHelper` has no common constructor.
  - Every committed schema below the current version is created, migrated to the current one and validated. A new
    version needs no new test.
  - One `Migrations.all` list feeds both `AppDatabase`'s builder and the test.
  - At every old version, the test seeds a Pending edit and the `notification_state` row, and reads both back after
    migrating.
  - Each hand-written migration adds a data test of its own.
  - One more test opens the real builder on a version 1 file.

### Time
- **An injected clock and time zone.**
  - Wall-clock time is read only through an injected `kotlin.time.Clock`.
  - Calendar dates come through an injected time-zone provider: a function, because the device's zone can change
    while the app runs.
  - The Composition root binds `Clock.System` and the system zone.
  - Waits are coroutine `delay`s.
- **The test clock.** `core:testing`'s test clock is `testScheduler.timeSource.asClock(start)`. `advanceTimeBy` then
  moves `now()` and every pending `delay` together.
- **A Konsist rule (`[AF-…]`).** It forbids `Clock.System`, `System.currentTimeMillis` and
  `TimeZone.currentSystemDefault()` outside the Composition root.

### Fakes
- **Where they live.**
  - `core:testing`: the fakes of core seams, such as the test clock and the fake `HttpEngine`.
  - `features/<name>/testing`: the fakes of a Feature's `api`.
    - The module is made when a second module's test needs one of them.
    - It depends only on `api` and `core:model`.
    - Only test source sets import it, as `[AF-ARCH-09]` requires for `core:testing`.
  - Tests never use `core:sample`. They build their own fixtures, so editing the Offline sample can't break an
    assertion.
- **Three network seams.**
  - **Repositories, the Outbox, SyncSteps and the Inbox's walk:** a scripted fake of the Feature's remote data source.
    - It queues answers and records calls.
    - It returns three typed failures: a refused token, an entry deleted elsewhere and a rejected edit.
    - It isn't the Offline sample's fake of the same interface.
  - **Each Apollo remote data source:** Apollo's test transport, from `apollo-testing-support`.
  - **The throttle and refused-token recognition:** the real `ApolloClient` and interceptor over a scripted fake of
    Apollo's `HttpEngine`. The fake answers with status codes, `Retry-After`, `X-RateLimit-*` and the "Invalid token"
    body, timed by the test clock.
- **Stateful parts run on real Room, in memory with the bundled driver.** No DAO is faked.
  - The parts:
    - the Outbox;
    - the SyncSteps;
    - the Inbox;
    - the airing job, with a recording `SystemNotifier`;
    - the Sync runner's 6 h check.
  - One test per rule of ADR-0066, ADR-0072, ADR-0073 and ADR-0075, and one per HTTP 400 outcome. Each test is named
    after its rule.
- **Pure rules are tables of cases in `commonTest`:**
  - the entry rules;
  - the score rule, against AniList's tables;
  - the advanced-score mean;
  - search-text normalisation;
  - the `_STYLISED` mapping;
  - the "Wallpaper" fallback.

### WorkManager
- **`androidx.work:work-testing`.** A test dependency of the Android host tests. It checks two things:
  - each worker, built through the Metro `WorkerFactory`, turns its runner's outcome into the right `Result`;
  - the scheduler's unique work (its names, constraints and policies, and the cancel at logout), through WorkManager's
    test driver.
- **Robolectric isn't documented.** Google documents `work-testing` only for instrumented tests, so its first issue
  proves it runs on Robolectric. If it doesn't, the workers' result mapping is tested without WorkManager and the
  dependency goes.

### The blurred cover
- **One golden pair** of the design system's cover component: the blur on and the blur off.
- **The image.** We draw it ourselves and commit it as a test resource under the project's licence.
- **How Coil gets it.** Through its preview handler, with Roborazzi's `inspectionMode(true)`. Only the test opts into
  Coil's experimental API.
- **The renderer.** Robolectric draws the blur with native graphics and hardware PixelCopy, the default since 4.14.
  Below SDK 35 the blur's edges are drawn wrong, so the test asserts `SDK_INT >= 35`.

### Where tests run
- **`ciCheck`:**
  - every unit and Room test;
  - the migration test;
  - the Android host tests;
  - Konsist;
  - Roborazzi;
  - ADR-0076's licence check;
  - the `PRIVACY.md` permission check;
  - `[AF-DB-02]`.
- **The rest:**
  - the smoke tests and the weekly `watch` workflow: ADR-0060 and ADR-0077, as amended;
  - the live-schema check: ADR-0031, as amended.
- **No nightly job.**

## Consequences
- **Amended ADRs:**
  - ADR-0060: the Guest smoke flow, the probe and skip, the release's smoke job, and `watch`.
  - ADR-0031: where the live-schema check runs.
  - ADR-0077: the desktop smoke test's live launch.
- **`core/database/AGENTS.md` changes with the first issue that adds an entity.** That's when `Migrations.all` and
  `[AF-DB-02]` exist to be named.
- **A schema change always costs a migration and a schema file,** from 0.1.0 on. Most migrations are a one-line
  `AutoMigration`.
- **A Feature's definition of done** gains "tests per ADR-0078".
- **A new test dependency:** `androidx.work:work-testing`.
- **Rejected:**
  - Destructive migrations before 1.0, shipped as GitHub pre-releases. v1 is 0.x, so every v1 update would lose unsent
    Pending edits and re-post notifications, and no release would be GitHub's "Latest".
  - One schema version per release: a second change in the same cycle would crash every developer's install.
  - Fake DAOs: they would test the fakes' SQL, not ours.
  - Kotest's property testing: a dependency where tables already cover each of AniList's score buckets.
  - `coil-test`'s `FakeImageLoaderEngine`: a dependency for one test.
  - Pinning the blur test to SDK 35: it would download another Android jar.
  - A nightly job.

## Amendment (2026-12-22): two libraries, and the clock rule's id
- **`kotlinx-datetime`,** in `core:common`. `TimeZone` and the calendar dates come from it, because `kotlin.time` has
  only the clock and `Instant`. It also parses AniList's `Date` header. It adds nothing to minSdk or to the desktop's
  Java runtime: both of its targets build on `java.time`.
- **`apollo-ast`,** in `build-logic` only. It parses the GraphQL operations for `[AF-NET-01]`, the one-top-level-field
  check of ADR-0073. It has Apollo's version, so it reads every document Apollo's own compiler reads.
- **The Konsist rule is `[AF-ARCH-15]`.** It also forbids `TimeZoneContext.System`, which replaces the now
  deprecated `TimeZone.currentSystemDefault()`. It covers tests too: a test that reads the system clock isn't repeatable.
