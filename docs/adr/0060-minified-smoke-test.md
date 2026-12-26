# 0060. The minified smoke test runs the release APK against the live API

Status: accepted (2026-11-27), by ticket 18 (spike S10), amended 2026-12-19 by ADR-0078, 2026-12-22 and 2026-12-26 (all below)

## Context
ADR-0038 relies on the libraries' own R8 rules and has a Maestro flow on the minified APK catch a rule that is missing. `verify` runs on every pull request, where no `SIGNING_*` secrets exist, so the release APK is unsigned and can't be installed. Two release-like APKs that install without secrets were weighed:

- `benchmarkRelease`, which `androidx.baselineprofile` creates from `release` and signs with the debug key. Its R8 rules are the release's, but it also reads `startup-prof.txt` from the copied release sources, so R8 lays out the dex for startup: two dex files where the release has one, and its R8 mapping lists 5,337 classes against the release's 5,244.
- The release APK itself, signed in a copy with a throwaway key.

The app can also run on its bundled sample (`-Panikanso.sample.offline=true`, ADR-0009), which doesn't depend on the API being up but skips Apollo, the REST call and their JSON parsing.

## Decision
- `./gradlew ciSmoke` (`:app:android`) builds the release APK with `assembleRelease` and runs `scripts/ci/android-smoke.sh`, which signs an unsigned APK in a copy with a throwaway key it keeps in `app/android/build/smoke/`, installs it on the connected device and runs `.maestro/smoke.yaml`. A signed APK is installed as it is. Gradle passes the variant's APK folder, whose `output-metadata.json` names the one APK to install (never an older file left in the folder), and the R8 mapping. `checkRelease` and `ciRelease` don't change.
- The flow starts the app with its data cleared, waits for Rick Sanchez in the list, opens him, and waits for his origin (from Apollo) and the episode "Pilot" (from the REST API through kotlinx.serialization). Its selectors are data, not UI strings, so they hold in any device language.
- It runs against the live API. With kotlinx.serialization's consumer rules dropped (`optimization.keepRules.ignoreFrom`), the live run failed ("The episodes could not be loaded.") and the offline-sample run passed. A failed flow runs once more, since the API does fail now and then (one run on 2026-11-27 got a 5xx); R8 breaks the app the same way every time, so a missing rule still fails both attempts (`SMOKE_ATTEMPTS`). CI never falls back to the offline sample, since it would hide exactly the failures the smoke test is for; the flag is only for narrowing a failure down on a developer's machine.
- A failure prints `[AF-RELEASE-05]` (ADR-0035) with the screenshots, the device's crash log and the mapping to retrace it with. `scripts/ci/selftest-rules.sh` can't plant a missing keep rule without a device and a build, so its plant runs the script with stand-ins for `adb`, `apksigner` and `maestro` whose flow fails, which proves the message, not the detection.
- The throwaway key lives in the build folder, so a `clean` makes a new one, and the copy on the device no longer updates. When the install fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the script pulls the installed APK; if an earlier smoke key signed it, it uninstalls and installs again (the flow clears the app's data anyway). A copy signed by any other key is left alone, and the script names the `adb uninstall` that would remove it.
- `scripts/ci/android-smoke.sh` and `reproducible-compare.sh` find `adb` and `apksigner` in the SDK through the sourced `scripts/ci/android-sdk.sh`.
- Maestro is pinned in `docs/RELEASING.md`, installed from its GitHub release zip, and runs with its analytics off (ADR-0018).

## Consequences
The smoke test tests the very dex a release ships. A Rick and Morty API outage longer than the retry fails it, and `verify` stays red until the API is back. The smoke install can't replace a copy of the app signed with a key other than a smoke key on the same device. `ciCheck` doesn't run it, since it needs a device. Ticket 19 runs it on the GitHub emulator runner.

## Amendment (2026-12-19): ADR-0078
The app now talks to AniList, so this section replaces two parts above:
- the flow bullet: Rick Sanchez, "Pilot" and the REST call;
- the consequence about a Rick and Morty API outage.

- **A Guest's flow on live AniList.** It starts with the app's data cleared:
  1. Home shows a Guest's login card. This needs no network and covers Room, DataStore and the design system.
  2. Discover's first Chart row shows a card. This covers Apollo, the throttle (ADR-0073) and R8 on the generated
     models.
  3. A search for "Cowboy Bebop" finds it, and it opens.
  4. Media details shows "Spike Spiegel". This covers the nested lazy request.
  5. His character page's Media tab shows "Tengoku no Tobira". This covers Navigation 3's serialized keys.
  6. Profile, its gear, then Settings: the licences list shows a library's name. This covers AboutLibraries' generated
     JSON.
- **Selectors and timing.**
  - The flow navigates by Compose test tags exposed as resource ids: `testTagsAsResourceId` at the Android root, and
    Maestro's `id:`.
  - It asserts data, AniList's or a library's name, never UI strings, so it holds in any device language.
  - It takes a screenshot at each step.
  - A run makes about 10–12 requests.
  - Each wait lasts 90 s, longer than a 429's lockout, which the throttle rides out.
- **It grows with the app.** Until those screens exist, the flow waits only for the start screen. Each Feature on the
  path adds its step in its own issue.
- **An AniList outage skips it, except before a release.**
  - `android-smoke.sh` first sends one small query from the runner.
  - If AniList isn't answering (a timeout, a 5xx, a 524, or a 403 "API disabled"), the job passes with a warning
    annotation and the flow doesn't run.
  - A 429 waits out `Retry-After`. AniList may block an IP that ignores it.
  - Otherwise the flow runs, with its second attempt.
- **A release can't skip.** `release.yml` gains an emulator job that runs `ciSmoke` with skipping off, before anything
  is published.
- **It also runs weekly.** A scheduled `watch` workflow runs it on `main`, beside the live-schema check (ADR-0031). It
  skips as a pull request does, since an outage isn't a change on AniList's side. A failure emails the owner.
- **The new consequence.** An AniList outage no longer blocks a pull request. A missing keep rule merged during one is
  found by the next pull request, the weekly run or the release.

## Amendment (2026-12-22): the probe's own script, and one smoke workflow
- **`scripts/ci/probe-anilist.sh`** asks the question, not `android-smoke.sh` itself, so other live tests can share it.
  `android-smoke.sh` calls it before it touches the device, except for an APK of the Offline sample.
- **What counts as not answering,** besides the list above: a failed connection, a second 429 after the first one was
  waited out, and a `Retry-After` of more than five minutes. After any other answer the flow runs, so a change on
  AniList's side can't go on being skipped.
- **The switch** is `-Panikanso.liveChecks.skipOnOutage`, true by default. With `false`, an outage fails `ciSmoke` with
  `[AF-RELEASE-05]` before the flow. `ciRelease` never skips a live check, whatever the switch says. `ciWatch` reads it
  too (ADR-0031).
- **One workflow.** `.github/workflows/smoke.yml` holds the emulator job, and `verify.yml`, `watch.yml` and
  `release.yml` call it. The release's build waits for it.

## Amendment (2026-12-26): an emulator that goes offline
- **What happens.** CI's emulator sometimes drops its connection to adb as Maestro clears and starts the app, and has it
  back in under a second. It hit the first attempt in 6 of 47 runs, and twice the second one too, which then blamed the
  app.
- **Why.** The break is in the emulator's own bridge between adb and the device: at the same moment adb's log says "read
  failed" and the device's `adbd` says "write failed". The device keeps running, and the runner has memory to spare. It
  happened with emulator 37.3.10 and platform tools 37.0.3, in 34 of about 1,600 launches by Maestro and in none of
  6,600 `adb shell pm clear`. Neither turning off adb's burst mode nor clearing the data before the flow prevents it, and
  without its vsock pipe the emulator doesn't boot. So there is nothing of ours to fix, and Maestro doesn't reconnect
  (<https://github.com/mobile-dev-inc/Maestro/issues/3720>).
- **What the script does.** `android-smoke.sh` waits before each attempt until the device is online and booted, and has
  adb reconnect an offline one, for at most three minutes. An attempt that lost the connection says nothing about the
  app, so it is repeated and doesn't count. The fifth one fails the job: some emulators lost it three times in a row.
- **What it never does.** `SMOKE_ATTEMPTS` still limits the failures on a live device. An attempt counts as
  lost only when adb's error is its first one and the app didn't crash in it; any doubt makes it the app's failure.
- **The message.** When the device stays away, `[AF-RELEASE-05]` says that the emulator or device failed, not the app.
  The job fails all the same. `adb.log` joins the uploaded files.
