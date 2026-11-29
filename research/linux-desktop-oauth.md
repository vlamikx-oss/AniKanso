# Linux desktop OAuth: loopback or PIN

Research for the ticket "Linux desktop OAuth: loopback or PIN" (`.scratch/anikanso-v1-wayfinding/issues/02`).
Researched 2026-11-29. Constraint taken as given: the desktop packaging can't register a URL scheme (ADR-0048).

Sources, read on 2026-11-29:

- **[AL]** AniList's API docs, from their source, `github.com/AniList/docs` at commit `03281c0`:
  `docs/guide/auth/index.md`, `implicit.md`, `authorization-code.md`. The site, docs.anilist.co, refuses automated
  fetches; the Markdown is the same text.
- **[DP]** `build-logic/convention/src/main/kotlin/dev/vlamikx/anikanso/buildlogic/DesktopPackaging.kt` in this repo.
- **[CP]** The Compose Gradle plugin 1.12.2 jar from the Gradle cache, class `JvmApplicationDistributionsKt`.
- **[JL]** `jlink` runs from Temurin 25.0.5 on this machine (the measurement is below).
- Other clients' source, at their default branches: AniHyou (local checkout, commit `c532c26`), Mihon, Mangayomi,
  Taiga, curd, unyo, fubuki, manga-tui.

## What AniList allows

These facts decide most of the question. All of them are from [AL] unless marked otherwise.

- **One redirect URL per client.** To create a client you give "the name of your application" and "a redirect URL".
  It "can be any valid URI, including custom URI schemes".
- **Exact match.** For the authorization code grant: "The redirect URI you use in your authorization request must
  exactly match the redirect URI you used in your application settings." The implicit grant's authorize URL takes
  no `redirect_uri` at all (`?client_id={client_id}&response_type=token`), so it always goes to the registered one.
- **Tokens last 1 year, with no refresh and no scopes.** "AniList access tokens are long-lived. They will remain
  valid for 1 year from the time they are issued." "Refresh tokens are not currently supported." "Scopes are not
  supported. Access tokens provide (almost) full access to a user's data."
- **The implicit grant puts the token in the URL fragment.** "Their redirect will include a JWT `access_token`
  parameter in the URL **fragment**."
- **The grant to use.** The implicit grant is for clients where "your client credentials and secret cannot be
  securely stored", "typically websites or mobile apps". The authorization code grant needs the client secret in the
  token request and is for "server-based applications".
- **The PIN redirect.** "If you are absolutely unable to use an HTTP or custom URI scheme redirect, you can use the
  auth pin redirect URL. [...] they will be redirected to a page with an access token that they can manually copy and
  paste into your application." You set the client's redirect URL to `https://anilist.co/api/v2/oauth/pin`. "This flow
  can be used for both the Authorization Code Grant and the Implicit Grant."
- **PKCE is not mentioned** anywhere in [AL]. Treat it as unsupported (unverified).
- **Clients can't be deleted** once created. Unused ones are fine.

## Option A: a loopback redirect

### Does AniList accept it?

Yes, in practice. [AL] allows "any valid URI", and these open-source clients ship a registered `http://localhost`
redirect, each with **one fixed port**:

| Client | Redirect | Grant |
| :--- | :--- | :--- |
| Mangayomi, desktop build (`lib/services/trackers/anilist.dart`) | `http://localhost:43824/success?code=1337` | code, secret in source |
| curd, a Linux CLI (`internal/config.go`) | `http://localhost:8000/oauth/callback` | code, secret in source |
| unyo (`lib/config/config.dart`) | `http://localhost:9999/auth` | code, secret in source |
| fubuki (`src/anilist/auth.rs`) | `http://localhost:8080/callback`, listens on `127.0.0.1:8080` | code |

No client found uses `127.0.0.1` in the registered URL; `localhost` is what is known to work. `127.0.0.1` likely works
too (it is a valid URI), but that's unverified.

### Must the port be fixed?

Yes. Exact matching [AL] includes the port. RFC 8252 §7.3 asks servers to accept any port on a loopback redirect, but
[AL] doesn't say AniList does that, and every client above pins one port. So assume a fixed port (the RFC 8252
behaviour is unverified, and nothing should rely on it).

### Port conflicts

With one fixed port and one redirect per client, there is no fallback: if another program holds the port, the
browser's redirect reaches that program or fails, and login fails. The app can only say so and ask the user to free
the port. Worse, a local program that binds the port first receives what AniList sends (RFC 8252 §8.3 describes this).

### The grant makes it harder

- **Implicit grant:** the token is in the fragment, and browsers never send the fragment to the server (RFC 3986
  §3.5). The listener must first serve a small HTML page whose script reads `location.hash` and sends it back to the
  listener in a second request. It works, but it's a page and a script to maintain and test.
- **Code grant:** the code arrives as a query parameter, which the listener reads directly. But the token exchange
  needs the client secret [AL], and an open-source desktop app can't keep one: it would sit in a public GPL
  repository, as it does in Mangayomi, curd and unyo. Without PKCE, anyone who intercepts the code and has the public
  secret gets the token.

### What a listener costs in the bundled runtime

The bundled runtime holds the Compose plugin's default modules plus three of ours:

- Defaults [CP]: `java.desktop`, `java.logging`, `jdk.crypto.ec` (with `java.base`, which is always there).
- Ours [DP]: `RUNTIME_MODULES = listOf("java.instrument", "java.management", "jdk.unsupported")`, passed to
  `nativeDistributions { modules(...) }`.

Neither `jdk.httpserver` (for `com.sun.net.httpserver`) nor `java.net.http` is in it. Three ways to listen:

| Listener | New module or dependency | Cost |
| :--- | :--- | :--- |
| `java.net.ServerSocket`, a hand-written HTTP response | none: it's in `java.base` | 0 bytes; about 50 lines that parse a request line, which is the part to get right |
| `com.sun.net.httpserver.HttpServer` | add `"jdk.httpserver"` to `RUNTIME_MODULES` | **+333 KB** to the runtime image [JL] |
| Ktor server (`ktor-server-core` plus an engine such as CIO) | a new dependency, an ADR, and the runtime modules it needs | a few hundred KB to a few MB of jars (unverified), plus another library to keep in step with Ktor 3.6.1 |

The 333 KB is measured: `jlink --strip-debug --no-header-files --no-man-pages` over Temurin 25.0.5's runtime image,
with the seven modules above, gives 95,546,573 bytes; adding `jdk.httpserver` gives 95,879,905. The Compose plugin's
own `jlink` flags may differ, so the exact figure in the package may too. Whatever is added, run
`./gradlew :app:desktop:suggestRuntimeModules` and `ciDesktopSmoke` (`[AF-RELEASE-06]`).

## Option B: the PIN redirect

### Flow

1. The app opens `https://anilist.co/api/v2/oauth/authorize?client_id=<desktop id>&response_type=token` in the
   browser (Compose's `LocalUriHandler`, or `java.awt.Desktop.browse`, both in modules the runtime already has).
2. The user logs in and approves. AniList shows its PIN page with the token [AL].
3. The user copies it and pastes it into a text field in the app. The app checks it with a `Viewer` query and stores
   it.

Taiga, the long-standing Windows AniList client, does this: it opens the same implicit-grant URL with its client
`161` (`src/v1/sync/anilist_util.cpp`, `RequestToken`) and takes the pasted token (`Service::authorize(accessToken)`
in `src/sync/anilist/anilist_auth.cpp`). That client 161 is registered with the PIN redirect is inferred from that
flow, not verified. manga-tui (`docs/anilist.md`) uses the PIN redirect explicitly.

### UX

- One copy and one paste, **once a year**: the token lasts 1 year and can't be refreshed [AL]. A loopback login
  doesn't make that rarer; it only saves the paste.
- The login screen needs a short explanation, a button that opens the browser, a field that accepts a pasted
  token, and an error for an invalid one. Trim whitespace, and accept a pasted URL with `#access_token=...` too.
- Works with any browser, on another machine, and in a sandbox (such as a future Flatpak) that blocks listening
  sockets or opening URLs.
- When the token expires, requests fail with 401 and there's nothing to refresh: the app returns to the login
  screen. `TokenSource.refresh` in `docs/recipes/session.md` returns null on this API.

### Security

- No client secret in the app (implicit grant), no listening socket, no port another program can take.
- The token shows on screen and goes through the clipboard, where a clipboard manager may keep it in its history.
  The app can clear the clipboard after a paste it accepted (a nice-to-have).
- The token has near-full account access for a year [AL]. Store it as `docs/recipes/session.md` §3 says for the
  desktop. Users can revoke a client from their AniList settings (the exact page, Settings > Apps, is unverified).
- An attacker who can watch the screen or the clipboard of the user's session can already read the token file in
  the user's config folder, so the PIN flow adds little.

## One client or two?

**Two.** One client has one redirect URL [AL], and the two platforms can't share one:

- Android wants a redirect that comes back into the app: a custom scheme or an App Link.
- The desktop can't receive a custom scheme (ADR-0048), so it needs the PIN page or a loopback URL.

A loopback URL on Android is unusual and an App Link on the desktop does nothing, so no single URL serves both, except
two workarounds, both worse:

- Use the PIN redirect on Android too: it works, but it throws away the one-tap login Android can have.
- Host your own `https://` redirect page that is an App Link on Android and shows the token (or forwards it to a
  loopback listener) on the desktop. It needs a domain we control, `/.well-known/assetlinks.json` at its root, and a
  page to keep online. Too much for v1.

What other clients do:

- **Mangayomi** registers two clients, picked by platform: `13587` for Windows and Linux (loopback), `13588` for
  mobile (`mangayomi://success?code=1337`).
- **AniHyou** has one client, `8527`, for Android only, with `anihyou://auth-response` and the implicit grant
  (`core/base/.../Constants.kt`, the `anihyou` / `auth-response` intent filter in `app/src/main/AndroidManifest.xml`,
  the fragment parsed in `LoginRepository.parseRedirectUri`). Its Wear OS app gets the token from the phone, not
  from AniList.
- **Mihon** has one client, `16329`, Android only, implicit grant (`AnilistApi.kt`).
- **Taiga**, desktop only, one client, pasted token (above).

Nobody found serves Android and the desktop with one client. Dantotsu's source wasn't checked; it's Android only and
wouldn't change the answer.

## Recommendation

1. **The desktop uses the PIN redirect with the implicit grant.** It needs no secret, no listener, no runtime module
   and no new dependency, which fits ADR-0047, ADR-0048 and ADR-0050's small desktop shell, and the paste happens once
   a year. A loopback login would trade one paste a year for a fixed port that can collide, a socket another local
   program can steal, and either a public client secret (code grant) or a fragment-relay page (implicit grant).
2. **Android uses its own client with a custom scheme** and the implicit grant, as AniHyou and Mihon do. The app
   already owns the `anikanso` scheme for deep links (host `app`, `app/android/build.gradle.kts`); the auth redirect
   takes another host on it, so the two never collide.
3. **If the desktop later needs a loopback login**, register a third client rather than changing the desktop
   client's redirect: changing it would break the PIN login in every release already installed. Use the code grant
   with `com.sun.net.httpserver` (`jdk.httpserver`, +333 KB) and accept that the secret is public, or the implicit
   grant with a relay page.

The registrations, each made at https://anilist.co/settings/developer:

| Client | Name (suggested) | Redirect URL |
| :--- | :--- | :--- |
| Android | AniKanso | `anikanso://auth` |
| Linux desktop | AniKanso Desktop | `https://anilist.co/api/v2/oauth/pin` |

Notes for the implementation:

- Both use `response_type=token`, so neither app needs its client secret. Don't put either secret in the repository.
- The debug build (`applicationIdSuffix = ".debug"`) uses the same `anikanso` scheme. With both builds installed,
  Android asks which app opens `anikanso://auth`. A third client for debug builds (for example `anikanso-debug://auth`)
  avoids the prompt; it's optional.
- Client IDs aren't secret: keep them in code or build config, one per platform (Android in `androidMain`, desktop in
  `jvmMain`, behind a common interface).
- Since tokens can't be refreshed, the session recipe's refresh step becomes "on 401, end the session".
- This adds no dependency, so no ADR for one; the decision itself (two clients, PIN on the desktop) is worth an ADR
  when the `auth` Feature lands.

## Unverified

- That AniList accepts `http://127.0.0.1:<port>` (only `http://localhost:<port>` is seen in use).
- That AniList doesn't accept any port on a loopback redirect, per RFC 8252 §7.3 (every client pins one).
- That AniList doesn't support PKCE (the docs don't mention it).
- That Taiga's client 161 is registered with the PIN redirect (inferred from its paste flow).
- The page where users revoke a client, and the jar size of a Ktor server engine.
