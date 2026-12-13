# 0050. Desktop shell: what v1 includes

Status: accepted (2026-11-14), amended 2026-12-13 by ADR-0071

## Context
A production-ready desktop app needs more than a window, but each extra adds maintenance.

## Decision
The desktop shell lives in `app:shared/jvmMain`, and `:app:desktop` holds only `main()` and packaging. v1 includes:
- window size and position remembered across launches;
- a menu bar whose shortcuts come from the same definitions as the keyboard handling;
- app name, icon and launcher entry;
- data in the standard per-user folders, resolved by `AppDirs` in `core:common` (XDG on Linux, untested fallbacks for Windows and macOS, no library).

Not included: system tray, single-instance handling, in-app updates.

## Consequences
`AppDirs` is passed to the dependency graph the way the Android `Context` is. Updates come through distribution packages.
