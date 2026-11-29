# Research: Linux desktop background work and notifications

Ticket: `.scratch/anikanso-v1-wayfinding/issues/05-desktop-background-work.md`. Researched 2026-11-29 against
Compose Multiplatform 1.12.2, Temurin 25, Plasma 6 and GNOME 45 to 51. Claims are cited. **Unverified** marks what
no primary source here confirms and nobody has run.

## TL;DR

- **Notifications:** only the freedesktop `org.freedesktop.Notifications` D-Bus service gives real notifications
  on both GNOME and KDE. You can reach it by shelling out to `notify-send` (no new library, but it needs an
  external binary) or through `dbus-java` (about 450 KB, MIT, and it adds the JDK module `jdk.security.auth` to
  the runtime). Compose's `TrayState.sendNotification` and AWT `TrayIcon.displayMessage` need a working tray icon.
  On Linux they draw a homemade AWT balloon, not a native notification. They don't work on stock GNOME.
- **Periodic sync while the window is open:** a coroutine loop in the desktop shell, keyed to a stored
  "last synced" time. It needs no library, no tray and no change to ADR-0050.
- **Sync with the window closed:** this needs either a tray (an ADR-0050 change, and broken on stock GNOME through
  AWT) or a second process: a systemd user timer, or XDG autostart. Both need a headless `--sync` entry point. They
  also need some answer to two processes sharing the Room database, because ADR-0050 has no single-instance
  handling.

## What the template already provides

| Piece | Where | Relevance |
|---|---|---|
| Desktop shell: `application(exitProcessOnExit = false)` with one `Window` whose `onCloseRequest = ::exitApplication`, then `exitProcess(0)` | `app/shared/src/jvmMain/.../DesktopShell.kt` | Closing the window ends the process today. Running after close would mean keeping `application {}` alive with the window hidden. |
| Metro `AppGraph` built once per process from `AppDirs` and `BuildInfo` | `app/shared/src/jvmMain/.../AppGraph.kt` | A sync loop or a headless `--sync` mode would get its repositories from the same graph. |
| `AppDirs` (XDG data, config and cache folders) | `core/common/src/jvmMain/.../AppDirs.kt` | `$XDG_CONFIG_HOME` is also where an XDG autostart file goes (`~/.config/autostart/`). |
| `DispatcherProvider` and `DefaultDispatcherProvider` | `core/common/src/commonMain/.../DispatcherProvider.kt` | Dispatchers exist. **No application-wide `CoroutineScope` is bound in the graph.** `DataStoreBindings` makes its own `CoroutineScope(dispatchers.io + SupervisorJob())`. A sync scheduler would add one. |
| `SettingsStore` (DataStore file) | `core/datastore` | A place to keep `lastSyncedAt` and the notification preferences. |
| Room with `BundledSQLiteDriver` | `core/database/.../DatabaseBindings.kt` | Room's invalidation tracker works inside one process only, so a second process writing the database won't refresh the open window's flows (inference). |
| `main(args)` parses `--smoke-test` | `app/desktop/src/main/.../Main.kt` | The pattern for a `--sync` or `--background` argument. |
| Runtime modules: the Compose defaults `java.base`, `java.desktop`, `java.logging`, `jdk.crypto.ec` ([plugin source][cgp-modules], `JvmApplicationDistributions.kt`) plus `RUNTIME_MODULES = java.instrument, java.management, jdk.unsupported` | `build-logic/.../DesktopPackaging.kt` | Any new library must be followed by `./gradlew :app:desktop:suggestRuntimeModules`, then `ciDesktopSmoke` (`[AF-RELEASE-06]`). `java.desktop` already pulls in `java.xml`, `java.prefs` and `java.datatransfer` (`java --describe-module java.desktop` on JDK 25). |
| Not present | ADR-0050 | No tray, no single-instance handling, no background or autostart support. |

## 1. Tray: Compose `Tray` / AWT `SystemTray` on Linux

**How it works.** Compose's `Tray` is a thin wrapper over AWT. `isTraySupported` is `SystemTray.isSupported()`. The
composable calls `SystemTray.getSystemTray().add(tray)`. On an unsupported platform it logs to stderr and returns
([Tray.desktop.kt][compose-tray]). On X11, the JDK's `XSystemTrayPeer` counts the tray as available only when some
client owns the `_NET_SYSTEM_TRAY_S0` selection. That is the old XEmbed system-tray protocol
([XSystemTrayPeer.java][jdk-systray]). `XTrayIconPeer` then waits for the tray to reparent its icon window and
throws `AWTException("TrayIcon couldn't be displayed.")` on timeout ([XTrayIconPeer.java][jdk-trayicon]). The app
runs through XWayland on Wayland desktops (ADR-0048), so the question is who owns that X selection.

| Desktop | Does AWT's XEmbed tray icon appear? | Source |
|---|---|---|
| GNOME 3.26+ stock (for example Fedora Workstation) | **No.** GNOME has no tray. AWT reports it unsupported. | [dorkbox README][dorkbox] ("3.26+ ... Appindicator Support extension is needed") |
| GNOME with the "AppIndicator and KStatusNotifierItem Support" extension (GNOME Shell 45 to 51) | **Probably yes.** The extension "Adds AppIndicator, KStatusNotifierItem and legacy Tray icons support". It doesn't say whether legacy means XEmbed through XWayland. **Unverified.** | [extension metadata.json][appind-meta] |
| Ubuntu (ships that extension enabled) | As above. That Ubuntu enables it by default is widely reported. **Unverified here.** | n/a |
| KDE Plasma X11 | **Yes.** `xembedsniproxy` turns XEmbed icons into StatusNotifierItems. KDED loads it automatically. | [xembed-sni-proxy Readme][kde-xembed] |
| KDE Plasma Wayland (the app on XWayland) | **Yes, with bugs.** The proxy runs on Wayland sessions. KDE bugs report clicks failing or landing in the wrong place, fixed by newer XWayland (24.2+). | [KDE bug 489286][kde-489286], [KDE bug 468085][kde-468085] |

**Alternatives that speak StatusNotifierItem (SNI) directly**, which Plasma and the GNOME extension both prefer:

- **dorkbox SystemTray 4.4** (Apache-2.0). Latest on Maven Central is 4.4, `lastUpdated` 2023-08-21
  ([maven-metadata][dorkbox-meta]), so it has been dormant for about 3 years. Linux support goes through GTK3
  `GtkStatusIcon` or libappindicator over JNA, falling back to Swing. It doesn't support GTK4
  ([README][dorkbox]).
  - Dependencies ([pom][dorkbox-pom]): `jna-jpms` and `jna-platform-jpms` 5.13, `javassist`, `slf4j-api`
    1.8.0-beta4, `kotlin-stdlib-jdk8` 1.8, and seven `com.dorkbox` libraries.
  - One of those is `com.dorkbox:Updates`. **It phones home.** Five minutes after start, and every 4 hours after
    that, it POSTs an instance UUID and the registered class names to `http://updates.dorkbox.com/` over plain
    HTTP, unless the system property `dorkbox.updates.Updates.ENABLE` is set to something other than `true`
    ([Updates.kt][dorkbox-updates]). That clashes with `PRIVACY.md`, and the README even names the property
    wrong. It also needs libappindicator installed on GNOME.
  - **Not recommended.**
- **ComposeNativeTray** (`dev.nucleusframework:composenativetray`, MIT, with the Linux module under Apache-2.0).
  Latest is 2.1.7, `lastUpdated` 2026-09-30 ([maven-metadata][cnt-meta]). It is active, with a single maintainer.
  On Linux it uses D-Bus, which means SNI, and needs JNA ([README][cnt]).
  - Its `TrayApp` part is marked alpha.
  - The README doesn't mention notifications or Wayland.
  - It still needs the AppIndicator extension on stock GNOME, because GNOME has no SNI host either.
  - JNA adds native code to the trimmed runtime. Run `suggestRuntimeModules` and the smoke test.
  - **Unverified.** Nobody has run it.

**The cost of any tray.** ADR-0050 would need amending. Some way to keep the process alive with the window hidden
is needed, and so is single-instance handling, because a second launch must reach the tray process rather than start
another one. On stock GNOME the tray is invisible whatever the library, so a GNOME user who closes the window can't
reach the app or quit it except through a new launch.

## 2. Notifications

| Route | Needs a tray icon? | GNOME | KDE | Runtime and dependency cost | Notes |
|---|---|---|---|---|---|
| Compose `TrayState.sendNotification` → AWT `TrayIcon.displayMessage` | **Yes.** Compose sends through the `TrayState` attached to a live `Tray`, and a notification sent with none attached "will be lost" ([Tray.desktop.kt][compose-tray]). | **No.** Stock GNOME has no tray. | Balloon only | None | On X11 the JDK draws its own `InfoWindow.Balloon` next to the icon. It does nothing when the icon's position is off-screen ([XTrayIconPeer.java][jdk-trayicon]). It never reaches the desktop's notification centre or history. `xembedsniproxy` renders icons offscreen ([Readme][kde-xembed]), so on Plasma the balloon may never appear (**inference, unverified**). |
| D-Bus `org.freedesktop.Notifications` via **dbus-java** 5.2.0 | No | Yes | Yes | `dbus-java-core` 386 KB plus `transport-native-unixsocket` 8 KB plus `slf4j-api`. MIT ([README][dbusjava]). Java 17+ for 5.x, Java 21+ for 6.x. Its module descriptor `requires jdk.security.auth; requires transitive java.xml; requires transitive org.slf4j` ([module-info][dbusjava-mod]). `java.xml` is already in the runtime through `java.desktop`. **`jdk.security.auth` is new** and brings `java.naming` and `java.security.jgss`, then `java.security.sasl` (`java --describe-module`). The native transport needs JDK 16+ ([JEP 380][jep380]) and supports no file-descriptor passing, which Notify doesn't need. | Supports actions (the `ActionInvoked` signal), `replaces_id` and the `desktop-entry` hint. The app has to listen for signals for "Open" to work. You can bridge its slf4j logs into Kermit or let them drop. |
| Shell out to **`notify-send`** (libnotify) | No | Yes | Yes | No new JVM library and no new JDK modules (`ProcessBuilder` is in `java.base`). It relies on an external binary: `libnotify-bin` on Debian and Ubuntu (12.5 kB, [packages.debian.org][deb-libnotify]), `libnotify` on Fedora and Arch. Declaring it as a `.deb` dependency is easy. The `.rpm` route needs the spec template override that ADR-0045 already calls an adaptation point. | libnotify 0.8 supports `-a` app name, `-h string:desktop-entry:…`, `-r` replace id, and `-A` actions with `--wait`, which prints the chosen action to stdout (`notify-send --help`, 0.8.9). A missing binary must degrade quietly. |
| Shell out to `gdbus call … org.freedesktop.Notifications.Notify` | No | Yes | Yes | As notify-send, but needs `gdbus` from GLib, which nearly every desktop has (**unverified** as guaranteed) | Awkward quoting of `a{sv}` and no action handling without `gdbus monitor`. A fallback at best. |
| `org.freedesktop.portal.Notification` (xdg-desktop-portal) | No | Yes | Yes | Same D-Bus library cost | Meant for sandboxed apps. No Flatpak is built (ADR-0046 was withdrawn by ADR-0063), so it adds nothing over the plain service. **Not researched further.** |

**The spec.** `Notify(app_name, replaces_id, app_icon, summary, body, actions, hints, expire_timeout) → u`, with the
`ActionInvoked` and `NotificationClosed` signals ([D-Bus protocol][fdo-proto]). The `desktop-entry` hint names
"the desktop filename representing the calling program" ([hints][fdo-hints]). GNOME Shell's
`FdoNotificationDaemon` implements the interface at `/org/freedesktop/Notifications`. It finds the sending app
first by `desktop-entry` (`lookup_app("<id>.desktop")`), then by the window tracker's PID, then by
`<app_name>.desktop` ([notificationDaemon.js][gnome-notif]). So the hint should carry the launcher's file name, which
gives the right icon and grouping. jpackage names that file after the package and the app, probably
`anikanso-AniKanso` (**unverified**: check the installed `.desktop` name). Plasma implements the same service in
`plasma-workspace` (**not checked against source here**).

**Which actually work on GNOME and KDE.** Only the two `org.freedesktop.Notifications` routes, through dbus-java or
`notify-send`. The AWT and Compose route fails on stock GNOME, and at best draws a non-native balloon on KDE.

## 3. Cadence, autostart and running after the window closes

**A. While the window is open (no ADR change).** A scheduler in the desktop shell's graph does the work:

- It ticks every 15 minutes or so.
- It syncs when `now - lastSyncedAt >= 6 h`, keeping `lastSyncedAt` in `SettingsStore`.
- It also syncs at launch and on pull-to-refresh, as on Android.

Comparing wall-clock time to the stored timestamp copes with suspend and resume, and with an app left open for days.
A plain `delay(6.hours)` would drift over suspend (**inference**). Airing notifications are computed from the
synced airing schedule. While open, the app could arm in-process timers for episodes airing in the next window. The
cost is a small class plus an app-scoped `CoroutineScope` binding, which the graph lacks today. No tray, no new
library.

**B. Keep the process alive after the window closes (tray).** This is section 1. Compose can keep `application {}`
running with no visible `Window` (the window only shows while an `isOpen` state holds). The shell would need to drop
`exitProcess` on close. Without a visible tray there is no way back to the window on GNOME, short of single-instance
handling so that relaunching re-opens the hidden window. Both are excluded by ADR-0050 today.

**C. A second, headless process on a timer: a systemd user timer.** A `anikanso-sync.service` runs
`/opt/anikanso/bin/AniKanso --sync`, and a `.timer` uses `OnBootSec=` and `OnUnitActiveSec=6h`, or
`OnCalendar=` with `Persistent=true` to catch up on runs missed while asleep ([systemd.timer(5)][systemd-timer]).
Most GNOME and KDE distributions run systemd user sessions (**unverified for all targets**). The units could live
in the package under `/usr/lib/systemd/user/` with an opt-in `systemctl --user enable`, or be written by the app
into `~/.config/systemd/user/` when the user turns on background sync.

Costs:

- A headless entry point that builds the graph without a window. It must not touch AWT or Compose, or it fails
  with no display.
- JVM start-up on every run.
- Two processes can share the Room/SQLite file: SQLite handles locking, but the open window won't see the
  background run's writes until its own next query. Room's invalidation is per process. Alternatively, `--sync`
  could skip its run when a window process holds a lock file.
- Linux only, which is fine (ADR-0045).

**D. XDG autostart.** A `.desktop` file in `$XDG_CONFIG_HOME/autostart/` (`~/.config/autostart/`) launches at login.
`Hidden=true` disables it ([Autostart spec][fdo-autostart]). Only useful together with B, a tray process that starts
minimised. On its own it just opens the window at every login. Cheap to write from a settings toggle with
`AppDirs.config`'s parent.

**E. The Background portal.** `org.freedesktop.portal.Background` requests autostart and running in the background
for sandboxed apps. It isn't relevant without a Flatpak. **Not researched.**

## Comparison

| Option | Window closed covered? | GNOME stock | KDE (XWayland) | New dependencies and runtime | ADR impact | Maintenance |
|---|---|---|---|---|---|---|
| A. In-window scheduler + `notify-send` | No | Works | Works | None in the JVM. `libnotify-bin` as a package dependency. | None (a small ADR for the notify approach) | Low |
| A. In-window scheduler + dbus-java | No | Works | Works | About 450 KB, MIT. Adds `jdk.security.auth` (+3 modules) to `RUNTIME_MODULES`. Rerun the smoke test. | A dependency ADR | Low to medium (an active project; 6.x needs JDK 21, fine on 25) |
| B. Compose `Tray` (AWT) + `sendNotification` | Yes | **Broken**: no tray, no notification | Tray works (with click bugs on old XWayland), the balloon is dubious | None | Amend ADR-0050 (tray, single instance) | Medium. Behaviour depends on the extension and the proxy. |
| B. ComposeNativeTray (SNI) + D-Bus notifications | Yes | Needs the extension | Works | JNA, the library, plus a D-Bus notifier | Amend ADR-0050 + a dependency ADR | Medium to high (one maintainer, alpha parts) |
| B. dorkbox SystemTray | Yes | Needs the extension + libappindicator | Works | JNA, javassist, 7 dorkbox libraries, a **phone-home updater** | Amend ADR-0050 + a dependency ADR + a privacy review | High (dormant since 2023) |
| C. systemd user timer + `--sync` + D-Bus or `notify-send` | Yes (no UI) | Works | Works | As A | New ADR (headless mode, multi-process database) | Medium |
| D. XDG autostart | Only with B | n/a | n/a | None | Part of B | Low |

## Open points to verify by running

1. Compose `Tray` under XWayland on GNOME with the AppIndicator extension, and on Plasma 6 Wayland: does the icon
   show, and does `sendNotification`'s balloon appear at all?
2. The installed launcher's `.desktop` file name, for the `desktop-entry` hint.
3. The output of `suggestRuntimeModules` after adding dbus-java, and `ciDesktopSmoke` passing with
   `jdk.security.auth` added.
4. Whether `libnotify-bin` is installed by default on Ubuntu, Debian GNOME and KDE, and Fedora KDE.

[cgp-modules]: https://github.com/JetBrains/compose-multiplatform/blob/master/gradle-plugins/compose/src/main/kotlin/org/jetbrains/compose/desktop/application/dsl/JvmApplicationDistributions.kt
[compose-tray]: https://github.com/JetBrains/compose-multiplatform-core/blob/jb-main/compose/ui/ui/src/desktopMain/kotlin/androidx/compose/ui/window/Tray.desktop.kt
[jdk-systray]: https://github.com/openjdk/jdk/blob/master/src/java.desktop/unix/classes/sun/awt/X11/XSystemTrayPeer.java
[jdk-trayicon]: https://github.com/openjdk/jdk/blob/master/src/java.desktop/unix/classes/sun/awt/X11/XTrayIconPeer.java
[dorkbox]: https://github.com/dorkbox/SystemTray
[dorkbox-meta]: https://repo1.maven.org/maven2/com/dorkbox/SystemTray/maven-metadata.xml
[dorkbox-pom]: https://repo1.maven.org/maven2/com/dorkbox/SystemTray/4.4/SystemTray-4.4.pom
[dorkbox-updates]: https://github.com/dorkbox/Updates/blob/master/src/dorkbox/updates/Updates.kt
[appind-meta]: https://github.com/ubuntu/gnome-shell-extension-appindicator/blob/master/metadata.json
[kde-xembed]: https://invent.kde.org/plasma/plasma-workspace/-/blob/master/xembed-sni-proxy/Readme.md
[kde-489286]: https://bugs.kde.org/show_bug.cgi?id=489286
[kde-468085]: https://bugs.kde.org/show_bug.cgi?id=468085
[cnt]: https://github.com/kdroidFilter/ComposeNativeTray
[cnt-meta]: https://repo1.maven.org/maven2/dev/nucleusframework/composenativetray/maven-metadata.xml
[dbusjava]: https://github.com/hypfvieh/dbus-java
[dbusjava-mod]: https://github.com/hypfvieh/dbus-java/blob/master/dbus-java-core/src/main/java/module-info.java
[jep380]: https://openjdk.org/jeps/380
[deb-libnotify]: https://packages.debian.org/trixie/libnotify-bin
[fdo-proto]: https://specifications.freedesktop.org/notification/latest/protocol.html
[fdo-hints]: https://specifications.freedesktop.org/notification/latest/hints.html
[gnome-notif]: https://github.com/GNOME/gnome-shell/blob/main/js/ui/notificationDaemon.js
[systemd-timer]: https://www.freedesktop.org/software/systemd/man/latest/systemd.timer.html
[fdo-autostart]: https://specifications.freedesktop.org/autostart/latest/
