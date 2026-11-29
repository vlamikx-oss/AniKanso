# 0003. Declare jvm() in all shared modules

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0040 and ADR-0041

## Context
Host tests and Roborazzi benefit from a JVM target. The desktop app was deferred at first; since ADR-0041 it ships in v1.

## Decision
`anikanso.kmp.library` declares `androidLibrary` and `jvm()`. The `jvm()` target backs the desktop app and the common tests.

## Consequences
Fast common tests on the JVM and Room in-memory tests. Two compile targets in CI.
