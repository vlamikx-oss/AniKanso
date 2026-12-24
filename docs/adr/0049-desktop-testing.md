# 0049. Desktop testing: shared UI tests and a packaged-app smoke test

Status: accepted (2026-11-14), amended 2026-11-28 by spike S14, by ADR-0077, which waits for Home instead of the first frame, and on 2026-12-23, 2026-12-24 (below)

## Context
Roborazzi's desktop support is experimental. `runComposeUiTest` on the JVM renders offscreen with the desktop renderer. Some problems, such as a bundled Java runtime that lacks a module, show only in the packaged app.

## Decision
Shared UI tests on the JVM cover desktop behaviour. Android-host Roborazzi goldens stay the only visual gate, including the desktop-size layout, and there are no desktop goldens. `verify` starts the packaged desktop app on a virtual display with a smoke-test flag; it must draw its first frame and exit cleanly.

## Consequences
Desktop-specific rendering isn't pixel-checked. Spikes S13 (UI tests without a display) and S14 (packaged app on a virtual display) confirm the setup.

## Amendment (2026-11-28): spike S14
S14 passed with no fallback: the packaged app, started by `scripts/ci/desktop-smoke.sh` under `xvfb-run` in `ubuntu:24.04`, drew its first frame and exited with code 0, without forcing software rendering. `./gradlew ciDesktopSmoke` runs it in `verify`'s `check` job; a failure prints `[AF-RELEASE-06]`. The smoke flag is `--smoke-test`: the window prints one line and exits after its first frame. The app gets empty XDG folders under `app/desktop/build/smoke/`, so a run never reads or writes a user's data.

## Amendment (2026-12-23): a live start
`ciDesktopSmoke` starts the packaged app a second time, with `--smoke-test=live` and folders as empty as the first time's. Once Home is drawn, the app fetches the first row of Discover's landing from AniList, prints how many titles it got and exits, with code 1 if it got none. ADR-0077's amendment of 2026-12-19 says why: no other test sends a request through the shipped runtime. The start without a request stays first, so an app that doesn't start fails before AniList is asked. `ciRelease` runs `ciDesktopSmoke` too, where an outage of AniList fails it instead of skipping the live start.

## Amendment (2026-12-24): five timed starts
The start without a request now happens five times, so that `ciDesktopSmoke` can report how long Home takes to draw, as a median; the live start follows them. Each start requires the package's AOT cache. In `verify` the median goes to the job summary and fails nothing; in `ciRelease` one over 1.5 s fails with `[AF-RELEASE-10]`. `ciRelease` also starts the app once from the `.deb`, the `.rpm` and the `.tar.gz`, unpacked. ADR-0077 has the budget and the cache.
