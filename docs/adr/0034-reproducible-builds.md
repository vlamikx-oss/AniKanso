# 0034. Reproducible builds vs baseline profiles

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0045, amended 2026-11-22 by spike S8, amended 2026-12-19 by ADR-0077 and on 2026-12-22 (below)

## Context
F-Droid documents non-reproducible `baseline.prof`. `dexLayoutOptimization = true`, which some apps turn on, takes the risky dex-rewriting path.

## Decision
Keep baseline profiles with `dexLayoutOptimization = false`. `-Panikanso.reproducible=true` disables every `*ArtProfile*` task, and the F-Droid recipe sets it. `ciRelease` with the flag builds twice and runs `apksigcopier compare`.

## Consequences
Release CI is slower. Builds with the reproducible flag carry no startup profile. This covers the Android APK only; desktop packages aren't checked for reproducibility (ADR-0045).

## Amendment (2026-11-22): spike S8
- `:baselineprofile` generates the profiles on a connected device. They are committed under `app/android/src/release/generated/baselineProfiles/`, so a release build reads them and never needs a device. `profileinstaller` installs the profile where no app store does.
- **Stale outputs.** A disabled task leaves its output from an earlier build on disk, and packaging packs it. So the flag also runs Gradle's `clean<Task>` for each disabled task first. Without that, a reproducible build in a used checkout still shipped `baseline.prof`.
- **No VCS file.** Release builds set `vcsInfo.include = false`. AGP's `META-INF/version-control-info.textproto` differed between a git worktree and a plain copy of the same source, so the APK depended on how the source was checked out.
- **The second build runs in a copy.** `checkReproducibleRelease` runs `scripts/ci/reproducible-compare.sh`, which copies the source tree to another folder and builds there without the build cache, so a path or a cached output that leaks into the APK shows as a difference. A signed APK is compared with `apksigcopier compare`, an unsigned one byte for byte. A difference fails with `[AF-RELEASE-04]`.
- On one machine the APK was byte-identical twice even without the flag, `baseline.prof` included, and a build on Debian's OpenJDK 25 matched one on Temurin 25. The flag stays: F-Droid's report is about builds on different machines, which one machine can't rule out.

## Amendment (2026-11-28): no store recipe
- The template ships no store recipe (ADR-0063). The flag and `checkReproducibleRelease` stay, for any app whose
  store rebuilds the APK from source and publishes it only when it matches the developer's.

## Amendment (2026-12-19): ADR-0077
- **Five journeys.** `:baselineprofile` records five journeys instead of the cold start alone: a cold start to Home
  drawn, a Library scroll, Media details, the edit-entry sheet and Discover. They run on the Offline sample. Only the
  cold start goes into the startup profile.
- **Regenerated each release.** The owner regenerates the profiles on their phone as a release step. `ciRelease`
  refuses a profile that names an app class the build no longer has, so a stale profile can't ship. Pull request CI
  doesn't check it.
- **What stands.** `dexLayoutOptimization = false` and the reproducible flag stand.

## Amendment (2026-12-22): no profile is committed until the main screens exist
- The committed profiles were the template's, and named a Feature that no longer exists, so they are deleted. A release build works without one and only starts a little slower. The journeys above record new ones once the app has its main screens.
