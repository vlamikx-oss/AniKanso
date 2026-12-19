# 0022. Version literals validated against a formula

Status: accepted (2026-11-03), amended 2026-12-19 by the Privacy policy and release texts ticket (below)

## Context
A derived versionCode is rigid (no re-uploads). A manual one gets forgotten.

## Decision
`version.properties` holds `versionName` and `versionCode` literals, and Gradle computes nothing. Convention: `versionCode = MAJOR*1_000_000 + MINOR*1_000 + PATCH`. `ciRelease` fails on a formula mismatch or a tag ≠ `versionName`. git-cliff writes CHANGELOG.md (Keep a Changelog) and `fastlane/.../changelogs/<versionCode>.txt`.

## Consequences
Readable by any tool. Adaptation points: drop the check for hotfix codes, or add release-please.

## Amendment (2026-11-22): ticket 16
- `checkRelease` in `:app:android` holds the checks, and `ciRelease` runs it before `assembleRelease` and `bundleRelease`. It prints every violation at once: `[AF-RELEASE-01]` (formula, or a `versionName` that isn't three numbers), `[AF-RELEASE-02]` (tag), `[AF-RELEASE-03]` (signing).
- MINOR and PATCH must stay below 1000, and the code at or below 2_100_000_000, Android's largest. Pre-release names such as `1.0.0-rc1` don't fit the formula and are rejected.
- The release tag is `RELEASE_TAG` when set, else the pushed tag of a GitHub Actions run, else the `v…` tags on HEAD. `RELEASE_TAG` lets a maintainer try a release before tagging.
- Signing comes from `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD` only. Without them the release build is unsigned, and `ciRelease` fails.
- `scripts/ci/changelog.sh` runs git-cliff (`cliff.toml`) for both changelogs. The store file keeps the lines that fit in 500 characters. The generated files are committed in the release commit, not before.

## Amendment (2026-12-19): Privacy policy and release texts
Everything before AniKanso's first release is the template's history, so git-cliff would fill 0.1.0's changelog with
template work.
- **0.1.0 is written by hand** in all three places: the GitHub Release's body, `CHANGELOG.md` and
  `changelogs/1000.txt`. It says what AniKanso is and what v1 does. git-cliff covers only the commits after the
  `v0.1.0` tag.
- **Each later GitHub Release** is git-cliff's section for its tag, then a fixed footer:
  - which file to take: the APK for Android 12 or later; the `.deb`, `.rpm` or `.tar.gz` for Linux x64;
  - the `gh attestation verify` line;
  - links to `PRIVACY.md` and to the Linux desktop's known limits;
  - "Data from AniList. AniKanso isn't affiliated with AniList."
- **Titles are release notes.** A `feat` or `fix` pull request's title becomes the squashed commit (ADR-0062) and then
  a line of the notes. It is written for a person using the app, and `CONTRIBUTING.md` says so.
