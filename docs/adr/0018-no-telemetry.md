# 0018. No crash reporting or telemetry

Status: accepted (2026-11-03), amended 2026-12-19 by the Privacy policy and release texts ticket, on 2026-12-20 and on
2026-12-23 (below)

## Context
FOSS-first, with F-Droid anti-feature and privacy concerns.

## Decision
No telemetry or crash SDKs. `PRIVACY.md` says no data is collected. Release builds log only at Warn and above via Kermit to logcat/console. Opt-in ACRA with self-hosted Acrarium is a documented adaptation point.

## Consequences
Bugs come from user reports. Apps can add ACRA without an anti-feature.

## Amendment (2026-12-19): Privacy policy and release texts
AniKanso logs in to AniList, keeps the Viewer's data and token on the device and posts notifications. "No data is
collected" still holds, but `PRIVACY.md` has to say more, and keep up with what the app does.
- **What leaves the device.**
  - Requests to AniList's API. The token goes there and nowhere else (ADR-0069).
  - Requests to AniList's image servers.
  - Login happens on AniList's website, in the browser.
  - GitHub gets something only when the person submits Report a problem. The report is a public issue, and the form
    says so.
  - Nothing else: no push service (airing notifications are worked out on the device, ADR-0075) and no Google services.
- **No update check in v1.** The app never contacts GitHub on its own. The README tells people to follow releases
  with Obtainium or GitHub's release notifications.
- **`PRIVACY.md`** speaks plainly, for both platforms, about:
  - what is stored and where, including that the database isn't encrypted;
  - what leaves the device;
  - what backups keep (ADR-0069);
  - what is never collected;
  - every Android permission, with its reason;
  - how to remove the data, on the device and on AniList.
- **A checked permission list.**
  - A `ciCheck` task reads the release variant's merged Android manifest. It fails (`[AF-RELEASE-…]`) on any
    `<uses-permission>` that `PRIVACY.md`'s Permissions section doesn't name.
  - Permissions the app defines itself, such as AndroidX's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, are skipped.
  - A library adds permissions without anyone editing a manifest: WorkManager alone brings four.

A new permission, from code or from a library, now needs its sentence in `PRIVACY.md` before `ciCheck` passes.

## Amendment (2026-12-20): AnimeThemes.moe
A third service receives requests: AnimeThemes.moe's API, for an anime's Theme songs on Media details (ADR-0079).
- **What it gets:** the AniList id of the anime whose details are open. It gets no token and no account data.
- **No `idMal`:** the app sends no MyAnimeList id and contacts no MyAnimeList service.
- **Disclosure:** `PRIVACY.md` names AnimeThemes.moe under what leaves the device, and About credits it.

## Amendment (2026-12-23): what GitHub gets
Report a problem opens GitHub's bug form with the version, platform and device in the link. So GitHub gets those three
when the person opens the form, not only when they submit it. The report is public only once they submit it, and they
can edit all three first.

## Amendment (2026-12-23): the permission check
The check is `[AF-RELEASE-09]`, `checkPermissions` in `:app:android`. The Permissions section names each permission in
backticks: Android's by the short name, such as `INTERNET`, any other in full.
