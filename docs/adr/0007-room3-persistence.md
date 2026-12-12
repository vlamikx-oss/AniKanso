# 0007. Room 3 everywhere, Apollo cache in memory

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0040, amended 2026-11-21 by ADR-0053, amended 2026-12-12 by ADR-0065

## Context
Room 3.0 is stable and multiplatform. SQLDelight was the alternative. Apollo's SQL cache would add a second SQL stack.

## Decision
Room 3 for app data on both targets. Entities, DAOs, `@Database`, migrations and builder config live in commonMain. The only platform code is `expect fun platformDatabaseBuilder()`: both actuals use `BundledSQLiteDriver` and differ only in where the file lives. The Android `Context` and the desktop `AppDirs` come from DI. The Apollo normalized cache is memory-only.

## Consequences
One SQL stack, and offline behaviour comes from repositories. The bundled driver ships native libs, giving a larger universal APK. Konsist: only one `actual` in `core:database`.
