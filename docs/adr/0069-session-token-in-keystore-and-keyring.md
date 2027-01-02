# 0069. The session: the token in the Android Keystore or the desktop keyring, and no session scope

Status: accepted (2026-12-13), amends ADR-0057; amended 2026-12-20, 2026-12-22, 2026-12-23 (twice), 2026-12-24 and
2027-01-02 (below)

## Context
AniKanso logs in to AniList with the implicit grant. It uses two API clients: Android's redirects to `anikanso://auth`,
and the desktop's goes through AniList's PIN page, where the Viewer copies the token. The token is a JWT. It lasts a
year, can't be refreshed and gives near-full access to the account.

`docs/recipes/session.md` (ADR-0010) sketches a session:
- a `TokenSource` for the network clients;
- a DataStore file for the tokens;
- a `SessionScope` graph extension;
- a logout that clears Room.

Three of its choices don't fit as written:
- **Where the token lives.** A plain file in the app's storage goes into Android backups, and on the desktop into
  anything that syncs or copies the home folder. On Linux the usual choice is the freedesktop Secret Service, with a
  file only as the fallback when there is none. GitHub's CLI, Chromium, VS Code, Signal Desktop, JetBrains IDEs and
  Cryptomator all do this. `androidx.datastore:datastore-tink` encrypts a DataStore file with Tink. Tink keeps its
  key in the Android Keystore, but it has no desktop key store. On the JVM it adds about 5 MB, and a key stored next to
  the file is only obfuscation.
- **A `SessionScope`.** It doesn't fit, for three reasons:
  - every screen also serves a Guest;
  - the Viewer's data is Room tables that one transaction wipes (ADR-0065, ADR-0067);
  - Pending edits must outlive a token that AniList stops accepting (ADR-0066).
- **Refresh.** AniList has no refresh, so a refused token ends the session.

## Decision
- **Android.** The session is a Preferences DataStore file, `session.preferences_pb`, holding the token, the Viewer's
  id and the expiry.
  - It is encrypted by `datastore-tink`'s `AeadSerializer`, wrapped around `PreferencesFileSerializer`.
  - The key is an AES-256-GCM key in the Android Keystore under the alias `anikanso_session`. `tink-android`'s
    `AndroidKeystore` makes it at the first login, and it is kept across logouts.
  - Login opens AniList in a Custom Tab (`androidx.browser`).
  - The `anikanso://auth` redirect is accepted only while a login started in the app is waiting.
- **Desktop.** The token is an item in the Secret Service keyring, reached through `org.purejava:secret-service` on
  dbus-java.
  - `session.preferences_pb` in `AppDirs.config` keeps only the Viewer's id and the expiry. The first frame then knows
    the Viewer without D-Bus.
  - With no keyring, the token goes in that file, made owner-only (0600), and Settings says so.
  - If the keyring is locked and the Viewer dismisses the unlock prompt, the token is never written to the file. The
    session counts as lapsed until the keyring opens.
- **One seam, `TokenStore`**, holds the two implementations behind `core:network`'s `TokenSource`.
  - An Apollo interceptor sends the token to AniList's GraphQL endpoint and nowhere else.
  - `refresh` always returns null.
  - macOS and Windows later add their own key stores behind the same seam.
- **`core:datastore` holds two files**, settings and the session, through the same `PlatformDataStoreBindings` seam.
  The seam also wraps the Android serializer and sets the desktop file's permissions. This amends ADR-0057's "one
  Preferences file". The `auth` Feature's `data` owns the session's stored names.
- **Backups.** Android's backup and device transfer leave out the session file and the Room database, and keep the
  settings file. A restored app starts as a Guest, with the user's settings.
- **No `SessionScope`.** Metro's `AppScope` stays the only scope, so ADR-0051 stands. `auth:api` exposes the session
  state as a Flow: Guest, logged in, or lapsed, the last two with the Viewer's id.
- **A lapsed session keeps everything.** A session lapses when AniList refuses the token, when its expiry has passed,
  or when the session can't be read while a `viewer` row exists. The Viewer's data and Pending edits stay until the
  same Viewer logs in again. Only logout wipes them.

## Consequences
- **New dependencies.** Two are Android-only: `androidx.browser`, and `datastore-tink` with
  `com.google.crypto.tink:tink-android`. The desktop-only one is `org.purejava:secret-service` with dbus-java.
  - `datastore-tink` shares DataStore's version.
  - Renovate updates the others on their own.
  - None raises minSdk: `androidx.browser` needs 23 and `datastore-tink` 24.
- **Smoke tests.** The pull request that adds them runs the minified smoke test (`[AF-RELEASE-05]`). It also runs
  `suggestRuntimeModules` and then the desktop smoke test (`[AF-RELEASE-06]`), because dbus-java requires
  `jdk.security.auth` and perhaps `jdk.net`.
- **Notifications.** dbus-java is then part of the desktop app, so desktop notifications over D-Bus need no transport
  of their own.
- **Lost keys.** A lost Keystore key or an unreadable keyring costs a login, never the Viewer's Pending edits.
- **No keyring.** On a desktop without one, the token is as safe as the user's home folder, as with GitHub's CLI and
  git's `store` helper.
- **The recipe.** `docs/recipes/session.md` keeps its `SessionScope` and refresh for apps that need them. AniKanso
  follows the rest of it.

## Amendment (2026-12-20): a debug client
- **A third client for debug builds.** The Android debug build (app ID suffix `.debug`) uses the scheme
  `anikanso-debug` and its own AniList client, which redirects to `anikanso-debug://auth`.
  - Debug and release can then be installed together without every login redirect and `anikanso://` link opening a
    chooser.
  - Its public ID sits in `gradle.properties` beside the other two. The owner registers it before the Android login is
    built.
- **`SessionState` lives in `core:model`.** `data` Layers read it and can't see `auth:api`.
- **The recipe is gone.** `docs/recipes/session.md` is deleted with the template residue (ADR-0031 and ADR-0026,
  amended 2026-12-19), so the Consequences' last line no longer holds.

## Amendment (2026-12-22): how the session file is read and written
- **The key.** `anikanso_session` is used straight from the Android Keystore through Tink's `AndroidKeystore`, with no
  key set of Tink's own in between. The first write makes it, so a Guest's start never touches the Keystore. A read
  or a write that fails is tried once more a moment later, because the Keystore can be busy.
- **An unreadable file** is replaced by an empty one. A file that can't be opened at all counts as empty for that start,
  and stays as it is.
- **A refused token that can't be deleted**, on a full disk say, is gone from memory at once. The next start may send it
  once more, and AniList refuses it again.
- **The app waits for the first read** before it draws, as it does for the theme, so a Viewer never sees a Guest's app
  first. `auth:api`'s `Session` has `awaitState()` for code that runs before that, such as background work.
- **An expired token** lapses the Session when it is next asked for, and at the next start. No timer watches it. A
  Session that lapsed stays so while the app runs, even if the clock is set back.
- **One object**, `TokenStore`, is both the `Session` and the `TokenSource`, so the state and the token can't disagree.
- **On the desktop** the 0600 file holds the token too until the keyring arrives. Until then one
  `TokenStore` serves both platforms, and only the file under it differs.
- **Versions.** `datastore-tink` shares DataStore's version in `gradle/libs.versions.toml`. `tink-android` is in
  `gradle/app.versions.toml` (ADR-0029), newer than the one `datastore-tink` asks for.

## Amendment (2026-12-23): the login on Android
- **The redirect has an activity of its own.** `LoginRedirectActivity` takes `<scheme>://auth`, gives the address to the
  login that waits and brings `MainActivity` back. The Custom Tab is on top of `MainActivity`, so a browser that opened
  the redirect there would start a second one, without the screens the user had open. Android also keeps the intent that
  started an activity, and the token must not be in it.
- **Every login has a nonce**, the `state` parameter. A redirect without it, or with another one, fails the login: any app
  can open the address. The redirect never reaches `DeepLinkCodec` or the log.
- **A login waits in memory alone.** After a process death the screen says that nobody logged in, and a late redirect is
  dropped. While the app runs, a redirect counts even after the user came back without one.
- **The check sends the new token before anyone is logged in.** `core:network`'s `withCandidateToken` puts it on that one
  request, which no other request shares. Then the paged lists are reset, the token is saved, the `viewer` row is written
  and the Session says LoggedIn, in this order. If the row can't be written, the token is deleted again.
- **A token AniList didn't answer about** is kept while the screen is open, so "Try again" repeats the check alone.
- **Another Viewer than the lapsed one** first gets the logout's wipe, before the token is saved, so
  nobody sees someone else's data, even after a crash.
- **Background work** starts and stops in one place, `BackgroundWork` in the Composition root. A login and each start with
  a Viewer logged in start it, a logout stops it, and a lapse leaves it alone: a job then finds no Viewer and sends
  nothing.
- **`androidx.browser`** is in `gradle/app.versions.toml` (ADR-0029).
- **The desktop** has the login screen, but it opens no page yet: nothing could take the token AniList shows there.

## Amendment (2026-12-23): the login on the desktop, and the token in the keyring
This replaces "the 0600 file holds the token too until the keyring arrives" and "the desktop opens no page yet".
- **The login has a screen of its own**, `TokenLoginScreen`, with the page's two steps. `LoginKey` shows it on the
  desktop and Android's login on Android. The pasted text may be the token or the whole address of AniList's page. It is
  never logged, saved with the screen or taken off the clipboard.
- **One item** in the default keyring, "AniKanso – AniList login", has the attribute `application` with the app's bus
  name. A debug run has its own, "AniKanso debug – AniList login" under `dev.vlamikx.anikanso.debug`.
- **The start reads the file first**, which draws the first frame, and the keyring after it. Requests for the token wait
  for the keyring. A Session whose keyring stays locked then lapses.
- **What counts as no keyring:** no session bus, or nothing on it that answers as the Secret Service. The token goes in
  the file, and `Session.keptWithoutKeyring` says so, for Settings to show. A keyring that is too slow to answer, or
  fails after it was found, counts as locked, so the token never lands in the file because of a passing error. A computer
  whose keyring service has no keyring yet is asked to create one at a login, never at a start.
- **KDE's wallet.** KDE has no file that lets the bus start its wallet as the Secret Service. If nothing answers, the app
  starts it by KDE's own name, `org.kde.secretservicecompat`, and asks again. Otherwise a login before the wallet runs
  would put the token in the file.
- **A locked keyring.** Opening the login asks to unlock it again, and no new login is needed if it opens. A login that
  ends with it still locked stores nothing. A prompt after the start holds up no request: they go on without a token.
- **Prompts wait for the app's window.** The start reads the keyring before the window is there, and KDE's window manager
  leaves a prompt that opened first behind it, without a sign. So a prompt opens once the window has had the focus, or
  after 10 seconds without it. An open keyring needs no prompt and is read at once.
- **Real keyring tests.** `ciDesktopKeyring` runs the store against a headless gnome-keyring on a bus of its own: open,
  started only by the name of KDE's wallet, locked, missing and without a bus. `ciCheck` uses a fake, since it also runs
  on Windows.
- **Versions.** `secret-service` and dbus-java are in `gradle/app.versions.toml` (ADR-0029), in one Renovate group
  instead of each on its own.
- **`jdk.security.auth`** is in the desktop app's Java runtime. dbus-java logs in to the bus with it.

## Amendment (2026-12-24): the logout, and a login that deletes someone's changes
- **The order of a logout.** The Session becomes a Guest's, so nothing new starts and no request has the token. What runs
  for the Viewer ends. The saved login is deleted, background work is stopped, and the Viewer's data is wiped. AniList
  gets nothing. If a step fails, the later ones still run. A logout that has begun is finished even when the dialog that
  asked for it is gone, and a login waits for it.
- **`ViewerWork`**, in `core:common`, is how `auth` ends work it can't see. The Sync, the Outbox and `BackgroundWork`
  contribute one each. `cancelRunning` returns only once nothing runs any more: a late answer could store the Viewer's
  data again after the wipe.
- **`BackgroundWork`** so stops its jobs when the logout tells it to, before the wipe. It still stops them for a Session
  that becomes a Guest's, which covers a job that was started just then.
- **A keyring that is locked** keeps its item: a logout never opens a prompt, nor waits for one that is open. If the user
  unlocks the keyring at that prompt afterwards, the item is deleted then. Otherwise the next login replaces it, and until
  then no start reads it, because the session file names no Viewer.
- **The screens.** The app follows the Session: once a Viewer has become a Guest, every back stack closes down to its
  destination's own screen and Home is shown. That also holds for back stacks that are restored after the process ended.
- **Another Viewer than the lapsed one** still gets the wipe before the token is saved. If the lapsed one has Pending edits,
  the login asks first, once AniList has said whose the new token is. Until the user agrees nothing is stored or deleted,
  and leaving the question drops the new token.
- **AniList skips its Approve page** for a user who approved the app before, and documents no parameter that forces it. A
  login after a logout then goes straight to the account that the browser is logged in to.
- **In the Offline sample** a logout leaves a Guest, and a login needs no page: it returns at once.
- **"Sync and log out" waits for the Outbox alone.** Edits that lost a Conflict in that last flush no longer wait
  (ADR-0066), so the logout goes on. The offer to bring them back goes with the Viewer, like every message about them.

## Amendment (2027-01-02): a logout takes the notifications back, and a login starts them anew
- **`ViewerWork` has a third call, `clearShown`,** once the Viewer's data is wiped. The Composition root answers it by
  cancelling every notification the app posted (ADR-0075). It comes last, so that nothing is left to post another one.
- **A login of another Viewer than the lapsed one** does the same, because it wipes the data as well.
- **A login has a call of its own, `prepareLogin`,** after the Viewer is stored and before the Session says that they are
  logged in. What counts from the login starts there, such as the Airing notifications (ADR-0075). It is called for the
  same Viewer after a lapse too. If it fails, so does the login.
