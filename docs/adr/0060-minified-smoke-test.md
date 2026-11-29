# 0060. The minified smoke test runs the release APK against the live API

Status: accepted (2026-11-27), by ticket 18 (spike S10).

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
