# 0071. The desktop app works only while it runs, as one instance, and notifies over D-Bus

Status: accepted (2026-12-13), amends ADR-0050; amended 2026-12-20, 2026-12-23 (twice), 2027-01-01 and 2027-01-02 (twice, below)

## Context
On Android, the Library sync runs every 6 hours and posts airing and inbox notifications with the app closed. The
desktop shell has nothing like that: closing the window ends the process (ADR-0050). Three ways to keep working with
the window closed were weighed:
- **A system tray**, through Compose's `Tray` (AWT's XEmbed tray) or a StatusNotifierItem library.
  - Stock GNOME has no tray, so the icon never shows, and a hidden window comes back only through a new launch.
  - ComposeNativeTray adds JNA, is partly alpha and has one maintainer. dorkbox SystemTray is dormant, and its
    updater phones home every 4 hours.
- **A systemd user timer** that runs a headless `--sync` every 6 hours. It needs:
  - an entry point that never touches AWT;
  - a JVM start for every run;
  - units to install;
  - an answer to two processes sharing one Room file, whose invalidation tracker sees only its own process's writes.
- **Working only while the window is open**, which needs no library.

Only the freedesktop `org.freedesktop.Notifications` service gives native notifications on both GNOME and KDE:
- The tray balloon (`TrayState.sendNotification`, `TrayIcon.displayMessage`) needs a live tray, and the JDK draws it
  itself.
- `notify-send` needs libnotify, which the `.rpm` can't declare without overriding jpackage's spec template
  (ADR-0045).
- dbus-java is already in the desktop app, for the keyring (ADR-0069).

A second launch today starts a second process on the same Room file and session, and then:
- both flush the Outbox;
- both sync, and both post every notification;
- neither window sees the other's writes.

`:app:desktop:run` also resolves the installed app's folders, so the fast loop runs on the owner's real Library.

## Decision
- **Work only while the app runs.** There is no tray, no timer and no autostart. The sync runs only while a Viewer is
  logged in (ADR-0069), and only while the process runs, minimised or not:
  - at launch, once the session is read;
  - whenever 6 hours of wall-clock time have passed since the last finished sync, checked every 15 minutes, so
    suspend and an app left open for days are covered;
  - on pull-to-refresh and Ctrl+R.

  The last sync's time is kept in memory only, since every launch syncs. The Outbox keeps its own timing (ADR-0066),
  and closing the window quits after the Outbox's grace.
- **Notifications over D-Bus.** The desktop posts through `org.freedesktop.Notifications` with dbus-java.
  - The `desktop-entry` hint names the installed launcher's file, so the desktop shows the app's icon and groups its
    notifications.
  - **A click** raises the window, restoring it if it's minimised. It then pushes the target's NavKey, in the
    process, onto the back stack where Android's notification lands. ADR-0048's "no deep links" stands. Where
    focus-stealing prevention only lets the window ask for attention, that is accepted.
  - **Logout** closes every notification this process posted, by the ids it keeps in memory. The ids are never stored
    for a later run, because the notification server reuses them. At exit the app leaves its notifications to the
    desktop.
  - **Catch-up.** What happened while the app was closed is posted by the first sync after launch, by the same rule
    as on Android after the phone was off.
  - **No session bus.** With no session bus, nothing is posted and nothing is said.
- **One instance.** Before the graph opens Room, the app takes the well-known name `dev.vlamikx.anikanso` on the
  session bus and exports `org.freedesktop.Application`.
  - If another process owns the name, the new one calls that process's `Activate`, which raises its window, and
    exits.
  - `--smoke-test` and the Offline sample skip the check. Without a session bus there is no check.
  - This amends ADR-0050's "no single-instance handling".
- **A debug run is its own app**, as Android's debug build is `dev.vlamikx.anikanso.debug`. With `anikanso.debug`
  set, as `:app:desktop:run` sets it, the app uses:
  - `anikanso-debug` folders;
  - its own keyring item;
  - the bus name `dev.vlamikx.anikanso.debug`.

  It logs in through the same desktop AniList client.
- **dbus-java is declared directly.** The notifier and the single-instance check call dbus-java's API, so
  `gradle/libs.versions.toml` declares `dbus-java-core` and `dbus-java-transport-native-unixsocket` itself, at the
  version `org.purejava:secret-service` uses. Renovate updates the three together.

## Consequences
- **Nothing happens with the window closed.** Someone who closes the window gets no sync and no notification until
  the next launch, and the README's list of desktop limits says so. A tray or a timer later needs an ADR that amends
  this one.
- **No new library, so no dependency ADR.** ADR-0069 brought dbus-java in. Its runtime module `jdk.security.auth`
  and the desktop smoke test (`[AF-RELEASE-06]`) are already owed by the pull request that adds the keyring.
- **To check while building it:**
  - the installed launcher's file name, for the `desktop-entry` hint;
  - whether GNOME and KDE under XWayland let `Activate` and a click on a notification raise the window;
  - whether GNOME removes an app's notifications when its bus name disappears.
- **The fast loop no longer sees the installed app's data.** A developer logs in once in the debug app.

## Amendment (2026-12-20): the smoke test's bus name and the network's return
- **The smoke test takes the bus name.** `ciDesktopSmoke` runs the desktop app inside one `dbus-run-session`, so its
  timed and live launches take `dev.vlamikx.anikanso` like the real app. A missing D-Bus runtime module then fails the
  smoke test instead of a person's first launch. The Offline sample still skips the check.
- **Noticing the network come back.** The desktop has no connectivity callback.
  - It counts as offline from the first request that fails for lack of network.
  - Every 30 s, it then tries a TCP connection to `graphql.anilist.co:443` with a 5 s timeout. This isn't an AniList
    request and costs nothing against the rate limit.
  - The first success flushes the Outbox, and syncs if the last Sync failed (ADR-0072).

## Amendment (2026-12-23): what counts as offline, and as due
- **A request that times out** may mean a network that drops everything or an AniList that is slow. The app tries the TCP
  connection at once, and is offline only if that fails too.
- **Any answer from AniList** ends being offline as well, an error included. It needn't wait for the next try.
- **The 5 s cover looking the name up.** Java can't interrupt that, so a try that takes longer is left behind.
- **With no Sync finished yet,** the 15-minute check syncs, so a launch Sync that failed is tried again.

## Amendment (2026-12-23): dbus-java comes with the keyring
- **Declared for the keyring first.** `gradle/app.versions.toml` has `dbus-java-core` and its transport, not
  `gradle/libs.versions.toml` (ADR-0029). The notifier and the single-instance check use the same entries.
- **The transport is `dbus-java-transport-native-unixsocket`,** which uses Java's own Unix sockets.
- **The smoke test already has its bus.** `ciDesktopSmoke` runs in a `dbus-run-session`. Nothing in the app takes the bus
  name there yet.

## Amendment (2027-01-01): the network's return loads a page again
- **A page that says "You're offline" loads again by itself** once the network returns, on Android and on the desktop. It
  does what Retry does, once, and only for what is read from AniList. Logging in still waits for the user.
- **It goes in the Now lane** (ADR-0073), as the load that failed did: someone looks at the page that waits for it.
- **On the desktop that takes up to 30 s,** the time between two tries to connect.

## Amendment (2027-01-02): noticing another network
- **The desktop doesn't say when the network changes,** so the app compares the address it would send from, which the
  system's routes tell without sending anything. Another address is another network.
- **It only looks when a request is sent,** and every second while a query waits for its answer. ADR-0073 says what the
  change does to that query.
- **Not noticed:** whatever leaves the address as it was, such as a router that loses its own connection, or a Wi-Fi that
  went and came back while nothing was sent.

## Amendment (2027-01-02): one instance and the notifications, as built
- **A launch while the app is closing waits.** Once its window is closed, the app may send edits for 5 s more, with the
  database open. It keeps its name until the process ends, but no longer answers `Activate`. A launch in that time tries
  again every 200 ms and opens its own window once the name is free. After 10 s it ends.
- **A launch beside an app that hangs ends.** dbus-java waits 20 s for the answer. Two processes on one database would be
  worse than no window.
- **The training start has a bus name of its own,** `dev.vlamikx.anikanso.training`. Packaging on a computer where the
  app is open would otherwise raise that window and train nothing (ADR-0077).
- **The bus is tried once.** dbus-java would wait 10 s for a missing one before a window shows. An address that it can't
  use, such as an empty one, counts as no bus.
- **A popup that expires isn't gone.** The desktop may keep it in its list, so the app keeps its id, also when the desktop
  reports it as expired. Plasma reports nothing then, and a logout takes it out of Plasma's list.
- **The launcher entry is `anikanso-AniKanso`.** jpackage makes the name from the package's and the app's.
  `desktop-packages.sh` checks that the `.deb` and the `.rpm` have it. Without the entry, a desktop shows the app's name
  and no icon.
- **No cover.** A notification has the app's icon, a title and a text. The text is escaped where the desktop reads
  markup.
- **Plasma 6.8 under XWayland lets both raise the window,** a second launch and a click, also from minimised. GNOME is
  not checked yet.
- **Method names.** dbus-java takes a proxy's `notify` for `Object.notify` and sends nothing, so the Kotlin function for
  `Notify` has another name. A test on dbus-java's own bus, which runs in the test's process, covers what is sent.
