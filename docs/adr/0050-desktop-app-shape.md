# 0050. Desktop shell: what v1 includes

Status: accepted (2026-11-14), amended 2026-12-13 by ADR-0071 and on 2026-12-23 (below)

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

## Amendment (2026-12-23): how the process ends
On Linux the process sometimes stayed after the window had closed. `exitProcess`, and `Runtime.halt` too, end in the C library's `exit`, which runs the cleanup of every native library. By then Java has stopped its threads wherever they were. AWT's event thread could be handling an X11 error about the window that had just gone, holding Xlib's lock, which libGLX's cleanup then waited for without end.

- **The app ends with `_exit`,** which skips that cleanup. The system frees what the libraries held.
- **Java's shutdown work still runs,** because SQLite's driver deletes its unpacked library there. So the app doesn't call `_exit` itself: it registers it with glibc's `on_exit`, then exits as usual. The C library calls the last handler first, with the exit code.
- **It is registered once the window is closed** and its placement is saved, so it costs nothing at launch. A process ended by a signal still takes the old way.
- **The database and a running Sync are not waited for,** as before. SQLite rolls back a write that is cut short.
- **It calls the C library through Java's own foreign function interface.** The app therefore starts with `--enable-native-access=ALL-UNNAMED`, which Skia and SQLite need as well once Java refuses such calls by default. Where there is no `on_exit`, as on Windows and macOS, the process exits as before.

Waiting for AWT's thread to be idle was rejected: only Java's internal classes can tell, and another thread may hold the lock. A second thread that ends a hung process can't work, because Java has stopped that one too.
