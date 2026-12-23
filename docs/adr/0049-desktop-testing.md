# 0049. Desktop testing: shared UI tests and a packaged-app smoke test

Status: accepted (2026-11-14), amended 2026-11-28 by spike S14 and by ADR-0077, which waits for Home instead of the first frame

## Context
Roborazzi's desktop support is experimental. `runComposeUiTest` on the JVM renders offscreen with the desktop renderer. Some problems, such as a bundled Java runtime that lacks a module, show only in the packaged app.

## Decision
Shared UI tests on the JVM cover desktop behaviour. Android-host Roborazzi goldens stay the only visual gate, including the desktop-size layout, and there are no desktop goldens. `verify` starts the packaged desktop app on a virtual display with a smoke-test flag; it must draw its first frame and exit cleanly.

## Consequences
Desktop-specific rendering isn't pixel-checked. Spikes S13 (UI tests without a display) and S14 (packaged app on a virtual display) confirm the setup.

## Amendment (2026-11-28): spike S14
S14 passed with no fallback: the packaged app, started by `scripts/ci/desktop-smoke.sh` under `xvfb-run` in `ubuntu:24.04`, drew its first frame and exited with code 0, without forcing software rendering. `./gradlew ciDesktopSmoke` runs it in `verify`'s `check` job; a failure prints `[AF-RELEASE-06]`. The smoke flag is `--smoke-test`: the window prints one line and exits after its first frame. The app gets empty XDG folders under `app/desktop/build/smoke/`, so a run never reads or writes a user's data.
