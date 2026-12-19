# 0004. minSdk derived from dependencies, enforced mechanically

Status: accepted (2026-11-03), amended 2026-12-19 by ADR-0077 (below)

## Context
Policy: newest stable everything. minSdk must never block an upgrade, and Renovate can't detect minSdk conflicts.

## Decision
minSdk = max minSdk of all dependencies. `checkMinSdkFloor` (in `ciCheck`) reads resolved AAR manifests and prints `[AF-BUILD-01] raise android-minSdk ... from X to Y (required by g:a:v)`. Lint `ObsoleteSdkInt`/`NewApi` are errors. `tools:overrideLibrary` is banned (`[AF-BUILD-02]`).

## Consequences
Upgrades may drop old devices, so record each bump in CHANGELOG. Dead SDK checks fail CI after a bump and must be deleted.

## Amendment (2026-12-19): ADR-0077
minSdk is the highest of two things: every dependency's minSdk, and a product floor of 31 (Android 12). The floor is
there because the adult-cover blur uses Compose's `Modifier.blur`, which draws nothing before Android 12.
`checkMinSdkFloor` still raises minSdk when a library needs more, and nothing lowers it below 31. The bump from 26 is
recorded in CHANGELOG like any other.
