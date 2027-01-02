# Releasing

A release is a signed universal APK, an AAB, a CycloneDX SBOM and the Linux `.deb`, `.rpm` and `.tar.gz`, built by
`./gradlew ciRelease` from a commit tagged `v<versionName>`. Releases go to GitHub Releases only, with no store upload
(ADR-0020).

## Cutting a release

Start with the first step of [Before each tag](#before-each-tag), the baseline profiles, so that the changelog and the
tag have their commit.

1. Bump the literals in `version.properties` (ADR-0022). `versionCode` is `MAJOR * 1_000_000 + MINOR * 1_000 + PATCH`:
   `1.4.2` is `1004002`. Gradle computes nothing, so both lines change by hand.
2. Write the changelogs: `scripts/ci/changelog.sh` (needs git-cliff: `scripts/ci/install-tool.sh git-cliff`). It
   writes `CHANGELOG.md` and `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` from the Conventional
   Commits since the last tag. Read the store file: the stores show at most 500 characters, so the script keeps the
   first lines that fit. Shorten or reword it by hand if you like; it's a plain file.
3. Commit with `chore(release): <versionName>` (git-cliff leaves this commit out). Do the other steps of
   [Before each tag](#before-each-tag) with this commit, then tag it `v<versionName>`.
4. Try it locally with the signing variables set: `./gradlew ciRelease`. It needs a display (see
   [Desktop packages](#desktop-packages)).
5. Push the commit and the tag. The tag starts `.github/workflows/release.yml`, which first runs the smoke test on an
   emulator (below), then `ciRelease` with the signing secrets, attests the files' build provenance, and creates the
   GitHub Release with git-cliff's notes for the version (`scripts/ci/publish-release.sh`). docs/CI.md lists the
   secrets it needs.

`ciRelease` runs `checkRelease` and `checkLiveSchema` first, and nothing is built when one fails.
`checkBaselineProfiles` needs the compiled classes, so it runs after those and before R8. They print one line per
problem:

- `[AF-RELEASE-01]`: `versionName` isn't `MAJOR.MINOR.PATCH`, or `versionCode` doesn't follow the formula. The line
  gives the right code.
- `[AF-RELEASE-02]`: no tag of the built commit is `v<versionName>`.
- `[AF-RELEASE-03]`: a signing variable is missing, or the keystore doesn't exist.
- `[AF-RELEASE-07]`: `anikanso.sample.offline=true` is set, so the release would be the Offline sample.
- `[AF-RELEASE-08]`: AniList's live schema rejects an operation, or couldn't be downloaded. While AniList isn't
  answering, the release waits: run it again later.
- `[AF-RELEASE-11]`: a committed baseline profile names a class that the build doesn't have. Generate the profiles again
  (below).

The release tag is, first found first: `RELEASE_TAG`, the tag a GitHub Actions run was pushed for
(`GITHUB_REF_TYPE=tag`, `GITHUB_REF_NAME`), or the `v…` tags on HEAD. Set `RELEASE_TAG=v<versionName>` to try a
release before tagging.

The outputs, in `build/release/android/`, which the release workflow publishes as they are:

- `<applicationId>-<versionName>.apk`: universal, every ABI, no splits;
- `<applicationId>-<versionName>.aab`;
- `<applicationId>-<versionName>.cdx.json`: the CycloneDX SBOM of what the APK holds, the release runtime classpath
  (`cyclonedxDirectBom`, ADR-0023).

The desktop outputs, for Linux x64, are in `build/release/desktop/` (ADR-0045):

- `<applicationId>-<versionName>-linux-x64.deb` and `.rpm`: install the app to `/opt/anikanso` with a launcher entry
  and icon; the package is called `anikanso`;
- `<applicationId>-<versionName>-linux-x64.tar.gz`: the same app folder, `AniKanso/`, for distributions that take
  neither; start it with `AniKanso/bin/AniKanso`.

`./gradlew ciAssemble`, which `verify` runs on every pull request, builds the release APK, unsigned without the
signing variables, and the desktop app folder, `app/desktop/build/compose/binaries/main-release/app/AniKanso/`.

## Before each tag

CI can't do these: they need a phone, an account or someone who looks. Do them in this order, because the profiles are
part of the release candidate. Where several devices are connected, set `ANDROID_SERIAL` to the phone's.

**1. Generate the baseline profiles again,** on a phone with Android 13 (API 33) or later. Uninstall the app first: the
build with the sample is signed with another key. It takes twenty minutes or so. Keep the phone unlocked and its screen on.

```sh
adb uninstall dev.vlamikx.anikanso    # it may say that there is none
./gradlew :app:android:generateBaselineProfile -Panikanso.sample.offline=true
git add app/android/src/release/generated/baselineProfiles/
git diff --cached app/android/src/release/generated/baselineProfiles/
```

Read the diff. It should have classes under `dev/vlamikx/anikanso/` for Home, Library, Media details and Discover, and a
part that is gone should be one that the app no longer has. Commit both files, as
`perf(android): regenerate the baseline profiles`. [Baseline profile](#baseline-profile) says what is in them.

**2. Measure the start.** Build the release candidate with the [signing](#signing) variables set, install it, log in and
wait until your Library is there. Leave the network on. Android compiles what the profile names some time after the
install, when the phone is idle and charging. `compile` has it do that now, once the app has run for some seconds: it
copies its profile to where Android reads it. The next command then says `status=speed-profile`. `status=verify` means
that no profile was there, so the times would be those of a first day:

```sh
./gradlew :app:android:assembleRelease
adb uninstall dev.vlamikx.anikanso    # the sample, if it is still there
adb install app/android/build/outputs/apk/release/android-release.apk
adb shell cmd package compile -f -m speed-profile dev.vlamikx.anikanso
adb shell dumpsys package dexopt | grep -A 3 "\[dev.vlamikx.anikanso\]"
scripts/measure-startup.sh
```

The script starts the app ten times from nothing, and prints how long each start took to draw Home and the median. Over
500 ms it fails, and the release doesn't ship. The budget is for a Galaxy S25+ (ADR-0077): a mid-range phone takes
about twice as long. The script needs only `adb`, and runs in Git Bash on Windows too.

**3. Check the app logged in,** on the phone with the release candidate, and on a GNOME desktop with its package. CI has
no account, so nothing else tries this.

```sh
# On the GNOME desktop:
./gradlew :app:desktop:collectDesktopReleaseFiles
sudo apt install ./build/release/desktop/dev.vlamikx.anikanso-<versionName>-linux-x64.deb
```

On each:

- log in, and watch the Library sync;
- press +1 on a title, and see the new number on <https://anilist.co>. Then undo it, and see the old one there;
- log out, and see the login card on Home.

**4. Take the screenshots again** when a screen looks different from the ones in
`fastlane/metadata/android/en-US/images/phoneScreenshots/` and `docs/screenshots/`. On the phone,
`adb exec-out screencap -p >home.png` takes one.

## Desktop packages

`:app:desktop` packages the app with the Compose plugin's `jpackage` tasks: a Java runtime cut down to the modules the
app needs, its jars and a start script, as an app folder, then as `.deb` and `.rpm`. A small `Tar` task packs the same
folder as `.tar.gz`. The version is `versionName`; the metadata names the app only, no person and no address.
ProGuard is off, so the jars ship as they are (ADR-0047).

**JDK.** `jlink` and `jpackage` come from the JDK that runs Gradle, and the packages bundle its runtime, so CI runs
Gradle on Temurin 25 (spike S15). Android Studio's JetBrains Runtime has no `jpackage`; when Gradle runs on it, the
packaging uses `JAVA_HOME` instead, if that is a full JDK 25 or newer. Otherwise `checkRuntime` fails with
`'jpackage' is missing` and names the JDK: set `JAVA_HOME` to a JDK 25. Building the `.deb` needs `dpkg-deb` and
`fakeroot`, the `.rpm` needs `rpmbuild`; each package task fails without its tool, the app folder and `.tar.gz` don't.

**AOT cache.** The app folder holds `lib/app/app.aot`, a cache of the classes that a start loads, already linked, so the
app opens faster (ADR-0077). Packaging makes it: it starts the packaged app once, with
`compose.aot.training-run`, which the app treats as `--smoke-test`. That start uses empty temporary folders, sends no
request and ends once Home is drawn.

- **Packaging locally needs a display.** In a desktop session the window opens for a moment. Without one, on a server
  or in a container, put the tasks behind `scripts/ci/gradle-with-display.sh`, as CI does:
  `scripts/ci/gradle-with-display.sh ciAssemble`. It needs `xvfb-run` and `dbus-run-session`.
- **The cache fits only the files it was made with.** The JVM refuses it when a JAR or its timestamp isn't the one of
  the training run, and the app then starts without it, only slower. So copy an app folder with its timestamps
  (`cp -a`).
- **The packaged JARs are dated 2020-01-01.** `jpackage` copies the app folder into the `.deb` and the `.rpm` with new
  timestamps. So packaging gives all files that one date before the training run, and has `dpkg-deb` and `rpmbuild` set
  it again, through `SOURCE_DATE_EPOCH`. The `.tar.gz` keeps the timestamps as they are.

**Installing.** `sudo apt install ./<file>.deb` or `sudo dnf install ./<file>.rpm` puts the app in `/opt/anikanso`
and `AniKanso` in the launcher. The `.rpm` doesn't list the X11 libraries the app needs, which every desktop has; on
a minimal system, install `libXi libXtst libXrender libXext libX11 fontconfig freetype mesa-libGL` (ADR-0045).

The `.tar.gz` unpacks anywhere, so it can't carry a launcher entry with the right path. In the folder it was
unpacked into, this adds one for the current user:

```sh
printf '[Desktop Entry]\nType=Application\nName=AniKanso\nExec=%s/AniKanso/bin/AniKanso\nIcon=%s/AniKanso/lib/AniKanso.png\nCategories=Utility;\n' \
    "$PWD" "$PWD" >~/.local/share/applications/anikanso-AniKanso.desktop
```

Keep the file's name. The packages' entry has it too, and by it the desktop finds the icon for the app's notifications
(ADR-0071).

**Smoke test.** `./gradlew ciDesktopSmoke` builds the app folder and starts it six times under `xvfb-run`
(`scripts/ci/desktop-smoke.sh`), each time with empty data, config and cache folders under `app/desktop/build/smoke/`,
and with `-XX:AOTMode=on`, so an AOT cache that the JVM refuses fails the start:

- Every start takes the app's name on the session bus, and gives it back when it exits (ADR-0071).
- Five times with `--smoke-test`: the app prints how long it took to draw Home and exits. It sends no request. The
  median goes to the job summary. In `ciRelease`, a median over 1.5 s fails with `[AF-RELEASE-10]`; elsewhere it fails
  nothing, because shared runners vary by about a third.
- Once with `--smoke-test=live`: it then loads Discover's first Chart from AniList before it exits, which tries the
  bundled runtime's TLS. While AniList isn't answering, this start is skipped with a warning, as the Android smoke
  test is.
  `ciRelease` runs the task too, and never skips it.

`ciRelease` also starts the app once from each of the three packages, unpacked (`checkDesktopPackages`,
`scripts/ci/desktop-packages.sh`), to prove that the cache works there. It needs `dpkg-deb`, `rpm2cpio` and `cpio`.

Any other failure prints `[AF-RELEASE-06]` and the app's output: most often a Java module missing from the bundled
runtime, which only the packaged app shows. Run
`./gradlew :app:desktop:suggestRuntimeModules` after adding a library, and add what it lists to `RUNTIME_MODULES` in
`DesktopPackaging.kt`. It needs `dbus-run-session`, for a D-Bus session of its own.
Without `xvfb-run`, the window opens on your display for a moment.

## Baseline profile

The release APK can carry a baseline profile, which tells Android which classes and methods to compile ahead of time,
so the app starts and scrolls faster from its first runs (ADR-0034). `:baselineprofile` generates it on a device, from
the five journeys that a person makes most (ADR-0077):

1. a cold start until Home shows its titles;
2. the Library: Watching scrolled by three screens, two other tabs, then the manga;
3. Media details: opened from a row of the Library, scrolled to the last row, then back;
4. the sheet that edits an entry: one more episode, another score, then closed;
5. Discover: a row scrolled, its Chart opened and scrolled, back, then a search typed.

They run on the Offline sample, which needs no account and no network, in a release build that isn't minified. Each step
waits for a test tag, as the smoke test's do. A journey that can't find one fails and names it.

The profiles are committed in `app/android/src/release/generated/baselineProfiles/`, and a release build only reads
them, so building never needs a device. They are generated again before each release:
[Before each tag](#before-each-tag) has the commands. None is committed for now, and a release without one only starts a
little slower.

Two files are written. `baseline-prof.txt` is from all the journeys. `startup-prof.txt` is from the cold start alone,
and changes nothing in the APK, because dex layout optimization is off.

`ciRelease` compares both with the classes of the release build, before R8 renames them (`checkBaselineProfiles`). A
class of the app that the build doesn't have fails with `[AF-RELEASE-11]`: it was renamed or removed after the profiles
were generated. Pull requests don't check this, so a refactor never needs a phone.

To see what the profile is worth, measure a cold start with and without it on a real device (Macrobenchmark refuses an
emulator unless you add
`-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`):

```sh
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

## Reproducible builds

Some app stores build the APK again from source and publish yours, signed with your key, only if the two are
byte-identical. The ART profile
compiled into the APK (`assets/dexopt/baseline.prof`) is known not to be identical between machines, so
`-Panikanso.reproducible=true` builds without it: every `*ArtProfile*` task is skipped, and its output from an
earlier build is deleted. An APK built this way works the same; it just starts without the profile until Android has
profiled it on the device (ADR-0034).

`./gradlew ciRelease -Panikanso.reproducible=true` builds the signed APK, then runs `checkReproducibleRelease`
(`scripts/ci/reproducible-compare.sh`). The script copies the source tree to another folder, builds the APK there
again without Gradle's build cache, and checks with `apksigcopier compare` that the signature of the first fits the
second. It needs `apksigcopier` (`pip install apksigcopier`) and `apksigner` from the Android build tools. Without the
signing variables, `./gradlew :app:android:checkReproducibleRelease -Panikanso.reproducible=true` compares two
unsigned builds byte for byte instead, with no keys and no apksigcopier. When the APKs differ, it fails with
`[AF-RELEASE-04]`, keeps the second build and names the `diffoscope` command that shows where.

Release builds leave out AGP's `META-INF/version-control-info.textproto`: it records how the source was checked out
(a clone, a worktree, an archive), not what it contains.

**JDK.** The APK is built the same on any JDK 25, including a Linux distribution's own OpenJDK 25 such as Debian's
`openjdk-25-jdk-headless`, which a store's build server may use. Gradle and the compilers both run on it; no vendor is
pinned (ADR-0005).

## Smoke test

R8 shrinks and renames the release, using the libraries' own keep rules and none of ours (ADR-0038). A rule that is
missing only shows when the minified app runs, so `ciSmoke` runs a Guest's way through it, on live AniList (ADR-0060).
The flow, `.maestro/smoke.yaml`, starts the app with its data cleared and waits for the start screen, Home with a
Guest's login card. It then opens Profile, the gear and Licences, and waits for a library's name, switches to Discover,
waits for the first card of its first row, searches for "Cowboy Bebop", opens it and scrolls to "Spike Spiegel" among its
characters. Each Feature on the way adds its own step.

A step finds screens and controls by their Compose test tags, which are resource IDs on Android: `id: discover-screen`
is `TestTags.SCREEN` of `features/discover/presentation`. Name a tag `<feature>-<element>`, in kebab case, and keep it
in the `TestTags` object of its `presentation`; the items of the navigation bar have theirs in `app/shared`.
A step asserts data, never a UI string, so the flow passes in any device language, and it waits up to 90 s and ends with
a screenshot.

```sh
# With one emulator or device connected (ANDROID_SERIAL picks one of several), and Maestro installed:
./gradlew ciSmoke
```

It builds the release APK, signs an unsigned one in a copy with a throwaway key (no secrets needed), installs it, and
runs `.maestro/smoke.yaml` through `scripts/ci/android-smoke.sh`. The report, screenshots and logs go to
`app/android/build/smoke/`. A failure prints `[AF-RELEASE-05]`; with the debug build passing it usually means a missing
keep rule: retrace the crash with `app/android/build/outputs/mapping/release/mapping.txt`, and prefer a newer library
that ships the rule over a rule of our own.

The flow runs on live AniList, because the bundled sample skips Apollo and its parsing. A failed flow runs once more
(`SMOKE_ATTEMPTS`, default 2) to ride out a failing request; a missing keep rule fails both attempts.

**When the emulator goes offline.** Before each attempt the script waits up to three minutes (`DEVICE_TIMEOUT_SECONDS`)
until the device is online and booted. An attempt that lost the connection to the device is repeated and doesn't count,
unless the app crashed too. After five of them (`DEVICE_LOSSES`), or when the device stays away, `[AF-RELEASE-05]` says
that the emulator failed, not the app: choose "Re-run failed jobs". `adb.log` in the same folder has adb's own reason.

**When AniList is down.** `ciSmoke` first asks AniList one tiny query (`scripts/ci/probe-anilist.sh`). While AniList
isn't answering, it warns, runs no flow and passes, so an outage doesn't fail a pull request. A release can't skip it:
`release.yml` runs the same job first, with `-Panikanso.liveChecks.skipOnOutage=false`, and nothing is built or
published when it fails. Once AniList answers, choose "Re-run failed jobs" on the run's page.

To narrow a failure down on your own machine, `./gradlew ciSmoke -Panikanso.sample.offline=true` runs the flow on the
bundled sample, which skips the network. It gets as far as the results of the search, since the sample has invented
titles alone. An earlier failure there is outside the network code; otherwise what is left is the API or a rule
for its parsing, which the screenshots tell apart. A copy installed with an earlier smoke key, as after a `clean`, is
reinstalled; a copy signed with any other key has to be removed first: `adb uninstall dev.vlamikx.anikanso`.

**Maestro.** The smoke test is checked with Maestro CLI 2.12.1. Install it from its GitHub release, not with a piped
script: `scripts/ci/install-tool.sh maestro` downloads `maestro.zip`, compares it with the release's
`checksums_sha256.txt`, unpacks it and prints the folder to put on the PATH, as the `smoke` job of `verify` does. By
hand: download it from <https://github.com/mobile-dev-inc/maestro/releases/tag/cli-2.12.1>, compare it, and unpack
it so that `~/.maestro/bin/maestro` exists. It runs on Java 17 or later. The script turns Maestro's analytics off
(ADR-0018).

## Signing

The release is signed with the keystore these environment variables name. Nothing about signing is committed.

| Variable | Value |
| :--- | :--- |
| `SIGNING_STORE_FILE` | path to the keystore (`.jks` or PKCS12) |
| `SIGNING_STORE_PASSWORD` | the keystore's password |
| `SIGNING_KEY_ALIAS` | the alias of the key in it |
| `SIGNING_KEY_PASSWORD` | the key's password |

Without all four, `assembleRelease` still builds an unsigned APK for local checks, but `ciRelease` fails with
`[AF-RELEASE-03]`.

In the release workflow the four come from the repository's Actions secrets, the keystore as
`SIGNING_KEYSTORE_BASE64`, which `scripts/ci/release-keystore.sh` writes into a file (docs/CI.md).

Create a key once, keep it out of the repository, and back it up: an app signed with another key can't update the
installed one.

```sh
keytool -genkeypair -keystore release.jks -storetype PKCS12 -alias release \
    -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=<app name>"
```

The signing config holds the passwords, so Gradle's configuration cache of a release build may store them. Don't share
or upload that cache.

## Changelogs

`cliff.toml` maps the commit types to Keep a Changelog sections: `feat` to Added, `perf` to Changed, `revert` to
Removed, `fix` to Fixed and `fix(security)` to Security. A breaking change (`!` after the type, or a
`BREAKING CHANGE:` footer) stays in its type's section, marked **Breaking**; one of a type that is otherwise left out,
such as `refactor!:`, goes to Changed. Docs, tests, CI, build, chores and dependency updates (the `deps` scope) are left
out. Only the first line of a commit message is used, so write it for users.

## Store metadata

`fastlane/metadata/android/<locale>/` is the single source of the store listing (ADR-0032): `title.txt`,
`short_description.txt` (at most 80 characters), `full_description.txt` (at most 4000), `changelogs/<versionCode>.txt`,
and later `images/`. Most Android stores, and fastlane supply for Google Play, read this layout. No Ruby tooling is
needed.

## Adaptation points

- **Desktop packages for Windows or macOS:** `nativeDistributions` in `DesktopPackaging.kt` takes the formats
  `Msi`, `Exe`, `Dmg` and `Pkg`, but `jpackage` only builds for the system it runs on, so each needs a release job
  on that system (docs/CI.md). `AppDirs` already has untested folders for both (ADR-0050). Signing is per system:
  macOS needs a Developer ID and notarization (`macOS { signing { … } notarization { … } }`), Windows a code-signing
  certificate. Add each new package kind to the list `scripts/ci/publish-release.sh` requires.
- **Linux arm64:** the same packages, built on an arm64 runner (GitHub's `ubuntu-24.04-arm`): `jpackage` packages the
  runtime of the JDK that runs Gradle, so the architecture follows the runner. The file names say `linux-x64` in
  `DesktopPackaging.kt`; make that part follow `os.arch`, so two runners don't write the same names.
- **Shrinking the desktop app** with ProGuard: off on purpose (ADR-0047). To turn it on, enable
  `buildTypes.release.proguard` in `DesktopPackaging.kt`, set a ProGuard version that reads Kotlin 2.4's metadata,
  write keep rules for what the libraries load by reflection (kotlinx.serialization, Ktor, Room, Metro), and package on
  a JDK that ships `jmods`. Then run `./gradlew ciDesktopSmoke` and click through the app: a missing rule only fails
  at run time.
- **Hotfix or re-upload codes:** a store re-upload needs a new `versionCode` with the same name. Drop the formula
  check in `releaseVersionViolation` (`build-logic/.../ReleaseChecks.kt`), or widen it, and record the change in
  ADR-0022.
- **Pre-release names** such as `1.0.0-rc1` don't fit the formula. Allow them in the same function if you need them.
- **release-please** can bump the literals and write the changelog in a pull request instead of steps 1 to 3.
- **Play publishing:** fastlane supply reads the same metadata; see ADR-0020 for the other ways.
