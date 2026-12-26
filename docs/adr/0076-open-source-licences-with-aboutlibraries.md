# 0076. Open-source licences: AboutLibraries, built offline, one committed text per licence

Status: accepted (2026-12-19), amended 2026-12-24 (below)

## Context
Settings' About section lists the open-source libraries the app ships, on Android and the desktop (the Settings
ticket). Apache-2.0 and MIT ask for a copy of the licence to go with the binary, so a link to each licence isn't
enough. AniKanso is GPL-3.0-or-later (ADR-0064), so it may only ship libraries under compatible licences. ADR-0064
covers code copied into the repo, and nothing checks the licences of dependencies today.

Three constraints shape how the list is built:
- **Release APKs are reproducible** (ADR-0034, kept by ADR-0063). `checkReproducibleRelease` builds the release twice,
  the second time in a copy of the source without the build cache, and compares the APKs. So a build may depend only
  on the source and its resolved dependencies, never on a website being up or unchanged.
- **Renovate bumps dependencies** and can't run Gradle, so it can't regenerate a file a dependency bump makes stale.
- **Some libraries ship on one platform only:** WorkManager and Tink on Android, dbus-java and the Secret Service
  client on the desktop.

AboutLibraries 15.3.0 (2026-10-13, Apache-2.0) reads the build's dependencies into a list of definitions and shows
them with a Material 3 Compose list. It supports Android and the JVM from `commonMain` and is built for Kotlin 2.4 and
Compose 1.12, both older than the app's.

## Decision
- **AboutLibraries.** Its Gradle plugin `com.mikepenz.aboutlibraries.plugin` builds the list, and
  `aboutlibraries-compose-m3` shows it.
- **Built in `app:shared`, per platform, never committed.**
  - The plugin runs in `app:shared`, the Composition root, the only module that sees every dependency.
  - It writes one definitions file for Android and one for the desktop at build time, into `app:shared`'s generated
    Compose resources.
  - Neither file is committed, so a dependency bump never leaves a stale list behind.
- **No network.** The plugin runs with `offlineMode = true`, so it never downloads licence texts.
  - Each licence's text is committed once, in a folder of its own.
  - That folder isn't `LICENSES/`: REUSE reads `LICENSES/` as the licences of the repo's own files and flags any
    other licence there as unused (ADR-0061).
- **One check.** A new `ciCheck` rule fails when a dependency's licence has no committed text.
  - Only a GPL-3.0-compatible licence gets a text, so adding one is where compatibility is reviewed.
  - The rule's AF id comes with its code.
- **The screen.** `features:settings` shows the list at `LicencesKey`, opened from About's "Licences" row.
  - It is `LibrariesContainer` under the app's `MaterialTheme`.
  - AniKanso comes first, with the text of `LICENSES/GPL-3.0-or-later.txt`.
  - An interface in `settings`' domain gives the screen the platform's definitions, and the Composition root binds it.
    `features:settings` never reads `app:shared`'s resources.

## Considered options
- **Cash App's Licensee:** it checks licences against an allow-list, but its report has no licence texts and it has
  no screen.
- **Committing the definitions file,** as AboutLibraries' README suggests: it goes stale with every Renovate bump.
- **Downloading licence texts from spdx.org at build time** (the plugin's default): each release would depend on
  spdx.org being up and serving the same texts, which ADR-0034's reproducible build can't allow. Stores that rebuild
  from source, a later effort (ADR-0063), often build with no network at all.
- **Linking to each licence:** Apache-2.0 and MIT ask for a copy to go with the binary.
- **Our own list over `aboutlibraries-core`:** more code for a screen people rarely open.

## Consequences
- **A new dependency.** The desktop app bundles a trimmed Java runtime, so the desktop smoke test runs after the
  dependency is added (`[AF-RELEASE-06]`).
- **New licences need a person.** A dependency, or a Renovate bump, that brings a licence with no committed text fails
  `ciCheck` until someone checks the licence is compatible and adds its text.
- **REUSE.** The folder of licence texts needs its REUSE annotations in `REUSE.toml` (ADR-0061).
- **Configuration cache.** Upstream is still making the plugin configuration-cache compatible (issue #1369). The first
  implementation checks that the build still reuses its configuration cache.

## Amendment (2026-12-24): how the list is built and shown
- **The rule is `[AF-BUILD-03]`.** `checkLicences` in `:app:shared`, part of `ciCheck`, fails for a licence with no
  committed text and for a library that names no licence.
- **What the list holds.** The convention plugin `anikanso.licences` reads each platform's runtime classpath, and only
  that: the plugin's default adds what the code compiles against, so a list could name what the app doesn't ship. BOMs
  are left out, being lists of versions, and a library's platform artifact is one entry with its common one.
- **Where the versions are.** The plugin and the library are in `gradle/app.versions.toml`, as the template lacks them
  (ADR-0029). The plugin is on the Gradle plugin portal only.
- **The texts** are in `app/shared/aboutlibraries/licenses/`, one JSON file each, named after the licence's SPDX ID.
  Apache-2.0, BSD-3-Clause and MIT are the first three. MIT and BSD-3-Clause are the licences' general texts, with
  their placeholders for the year and the holder; the screen names the library's authors above them. `REUSE.toml` gives
  the files `LicenseRef-Licence-Text`, for they are neither the app's work nor under the licences they quote.
- **The text opens in a dialog of our own.** AboutLibraries' dialog reads a text as HTML on Android, which drops what
  stands in angle brackets, and its button opens a website. Ours shows the committed text, its paragraphs reflowed for
  narrow windows and large fonts.
- **The configuration cache is reused** with version 15.3.0. `scripts/ci/check-configuration-cache.sh` proves it on
  every pull request.

## Amendment (2026-12-24): each library's own copyright notice
MIT and BSD-3-Clause ask that the library's copyright notice goes with every copy, and a general text with placeholders
doesn't do that.
- **The notices are committed** in `app/shared/aboutlibraries/notices.json`, copied from the licence in each library's
  artifact or repository, with that source beside them. Where a library's own licence states none, the notice is `null`,
  and the text says so.
- **The build puts each notice into the licence.** The line `Copyright (c) <year> …` of a general text is where it goes,
  so the dialog shows the licence as the library gives it.
- **`[AF-BUILD-03]` also fails** for a library whose licence has such a line and that has no entry in the file. It can't
  tell when a library changes its notice; the version in the source says when it was last read.
- **NOTICE files.** Apache-2.0 asks to pass on a NOTICE file. None of the shipped libraries under it had one in its
  artifact on this date, and no check looks for one.
