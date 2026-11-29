# 0044. Common tests run on the JVM; Android host tests are opt-in

Status: accepted (2026-11-14)

## Context
With two JVM-based targets, common tests would run twice: on the JVM and on the Android host.

## Decision
Common tests run on the JVM target. Android host tests are off by default and exist only in modules that opt in: every `presentation` (Roborazzi + ATF), `core:designsystem`, and modules with Android-specific code (`anikanso.android.hosttest`).

## Consequences
Roughly half the test time for pure modules. Their code isn't exercised on the Android runtime in unit tests; the opted-in modules and the Maestro smoke test cover the Android side.
