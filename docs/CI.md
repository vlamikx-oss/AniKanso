# CI

CI runs on GitHub Actions, and only there (ADR-0019). Every piece of its logic is a `./gradlew ci…` task or a
`scripts/ci/*.sh` script, so you can run each job's commands on your own machine, and moving to another forge means
rewriting the workflow files, nothing else.

## The workflows

| Workflow | Runs on | Jobs |
| :--- | :--- | :--- |
| `.github/workflows/verify.yml` | every pull request, every push to `main` | `lint`, `check`, `smoke`, `rules`, `scaffolder` |
| `.github/workflows/release.yml` | a pushed tag `vX.Y.Z` | `smoke`, then `release` |
| `.github/workflows/watch.yml` | every Monday at 05:00 UTC on `main`, and by hand | `live`, `smoke` |
| `.github/workflows/smoke.yml` | a call from the other three | `smoke` |

**verify:**

- `lint`: `scripts/ci/lint-workflows.sh` (with actionlint), `scripts/ci/check-renovate.sh`, which validates
  `renovate.json5` in the pinned `renovatebot/renovate` image, and `scripts/ci/reuse-lint.sh`, which runs `reuse lint`
  in the pinned `fsfe/reuse` image: every file states its license and copyright (ADR-0061).
- `check`: `./gradlew --continue ciCheck`, then `scripts/ci/check-configuration-cache.sh`, which builds the lists of
  licences twice and expects the second build to reuse the configuration cache (ADR-0076). Then
  `scripts/ci/check-agent-context.sh`, which checks the AGENTS.md files: their length, and that every rule ID, path and
  Gradle task they name exists (`[AF-AGENT-02]`, `[AF-AGENT-03]`; it asks Gradle for the tasks, so it runs in
  this job). Then `ciAssemble` (the release APK and the desktop app folder), through
  `scripts/ci/gradle-with-display.sh`, because packaging starts the desktop app once to train its AOT
  cache (ADR-0077). Then `./gradlew ciDesktopKeyring`, which tests the desktop's token store on a headless
  gnome-keyring (ADR-0069), and `./gradlew ciDesktopSmoke`, which starts the packaged desktop app under
  `xvfb-run`, in a D-Bus session of its own, where each start takes the app's name (ADR-0071): five times until
  Home is drawn, whose median time goes to the job summary and never fails the job, then once more to load Discover's
  first Chart from AniList (ADR-0049, ADR-0077). `scripts/ci/install-keyring.sh` installs what the three need. It uploads the
  reports, test results and the desktop's logs (`reports`), the unsigned release APK with its R8 mapping
  (`android-release-unsigned`) and the desktop app folder (`desktop-app-linux-x64`).
  The shared UI tests run in `ciCheck` with no display and no `xvfb-run` (spike S13).
- `smoke`: the workflow `smoke.yml`, below.
- `rules`: `scripts/ci/selftest-rules.sh`, which proves that every rule in docs/RULES.md still fails (ADR-0035).
- `scaffolder`: `scripts/ci/check-scaffolder.sh`, which checks in a copy of the repository that
  `scripts/new-feature.sh` refuses bad names and leaves the copy as it was, then generates a Feature and a second
  screen in it and runs `ciCheck` there, which must be green with no edits (ADR-0024).

**release:** `smoke.yml` with skipping off, and once it passed: `scripts/ci/release-keystore.sh`,
`scripts/ci/install-keyring.sh`, `scripts/ci/gradle-with-display.sh ciRelease` (the Android files and the Linux `.deb`,
`.rpm` and `.tar.gz`; `ciDesktopSmoke`, which skips nothing there and fails when Home takes over 1.5 s to draw; and a
start of the app from each of the three packages),
`actions/attest` over every file in `build/release/`,
then `scripts/ci/publish-release.sh`, which creates the GitHub Release with git-cliff's notes for the tag.
docs/RELEASING.md describes the whole release.

**smoke:** `./gradlew :app:android:ciAssemble`, then `./gradlew ciSmoke` on an Android 15 (API 35) emulator, after
`scripts/ci/free-disk-space.sh`, `scripts/ci/enable-kvm.sh` and `scripts/ci/install-tool.sh maestro`. It uploads
`app/android/build/smoke/` (`smoke`). See docs/RELEASING.md. The other three workflows call it, so a pull request runs
the very steps a release depends on (ADR-0060).

- **The probe.** `ciSmoke` first runs `scripts/ci/probe-anilist.sh`, which sends AniList one tiny query. While AniList
  isn't answering, the job passes with a warning on the run's page, and no flow runs. A 429 is waited out as its
  `Retry-After` says. `ciDesktopSmoke` asks the same before its live start.
- **The emulator.** It sometimes loses its connection to adb. The script waits for it and repeats an attempt that this cost,
  and when the emulator stays away, `[AF-RELEASE-05]` says so instead of blaming the app (ADR-0060).
- **Skipping off.** `-Panikanso.liveChecks.skipOnOutage=false` makes an outage a failure. `release.yml` sets it through
  the workflow's input `skip-on-outage`, and `ciRelease` never skips a live check.

**watch:** `smoke.yml` on `main`, and `./gradlew ciWatch`, the checks against live APIs that no pull request runs
(ADR-0031, ADR-0078). It runs `checkLiveSchema`, which downloads AniList's schema into `core/network/build/liveSchema/`
and fails with `[AF-RELEASE-08]` for each operation the schema rejects. While AniList isn't answering, it passes with a
warning. `ciRelease` runs the same check and fails then, so the release waits. `checkLiveSchemaAnimeThemes` does the
same for AnimeThemes.moe (ADR-0079), and only here: a release never waits for it.

- **A failed `watch` run emails the owner.** GitHub mails whoever last changed the workflow's `cron` line, when
  their notification settings (Settings → Notifications → Actions) send email for failed workflows. A run started by
  hand mails whoever started it.
- **By hand:** Actions → watch → Run workflow, or `gh workflow run watch.yml`.
- **In a public repository,** GitHub turns a schedule off after 60 days with no activity. Turn it on again on the
  workflow's page.

## A test JVM that crashes or stands still

`TestJvmConventionPlugin` in `build-logic` sets this for every test task:

- **A crash leaves a report,** `hs_err_<task>_<pid>.log`, in the root `build/reports/crashes/`, and no core dump. The
  `rules` and `scaffolder` jobs test copies of the repository, so they name that folder in `ANIKANSO_CRASH_REPORTS`.
- **On CI a test task fails after 10 minutes,** even when its JVM is stuck and answers nothing. The slowest one
  took 225 seconds in the slowest of 17 runs (December 2026), and the job may take 60 minutes. Elsewhere there is no
  limit, because a busy machine can take longer.
- **The upload runs always,** also when the job is cancelled or reaches its limit: `check` puts the reports in
  `reports`, the other two in `crash-reports-rules` and `crash-reports-scaffolder`.

Two test runs aren't under the plugin. `build-logic` can't apply it to its own tests, so its build script sets the same.
`scripts/ci/desktop-keyring.sh` starts its JVMs itself: each has 5 minutes, and its report goes to
`features/auth/data/build/keyring/`, which `check` uploads too.

## The rules for the YAML

`scripts/ci/lint-workflows.sh` fails `verify` when a workflow breaks one of them:

- `[AF-CI-01]`: a `run:` step, and the emulator runner's `script:`, is one line that calls `./gradlew` with `ci…` tasks
  (and `-P…` or `--…` flags) or one `scripts/ci/<name>.sh` script with plain arguments. No pipes, `&&`, quotes,
  variables, several lines, other `shell:` or `working-directory:`. A value from the event goes into the step's `env:`,
  never into the command: `${{ }}` in a command is a script injection waiting to happen.
- `[AF-CI-02]`: a workflow sets top-level `permissions:` (jobs widen them for themselves), and every `uses:` is an
  action from the allowlist at the top of the script, pinned by its full commit SHA with the version as a comment:
  `actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1`. Renovate moves both (ADR-0023). A reusable
  workflow of this repository, `./.github/workflows/<name>.yml`, needs no pin: it comes from the same commit.

`gradle/actions/setup-gradle` runs with `cache-provider: basic`, because its default is a commercial caching service
with its own terms, and with its cache off: the jobs share a cache of their own (below).

## The download cache

Maven Central limits how much one address may download, and GitHub's runners share theirs: a job that downloads every
dependency can get `429 Too Many Requests`. So the jobs of `verify`, `smoke` and `watch` restore one shared entry of
GitHub's cache (ADR-0023):

- **What it holds:** what a build downloads, nothing it makes. That is Gradle's `modules-2` folder, the Gradle
  distribution and the Android jars that Robolectric fetches into `~/.m2` itself. A build's own outputs stay out.
- **Who writes it:** the `check` job on `main`, once it's green. `ciCheck`, `ciAssemble` and `ciDesktopSmoke`
  download what the other jobs need too. A pull request only reads it.
- **Its key:** a hash of the version catalogs, the build scripts and the convention plugins. When one of them changed,
  a job restores the newest entry of the same Gradle version instead and downloads only what is new. A new Gradle
  version starts an empty one, so old libraries don't pile up.
- **The copies of the repository** that the `rules` and `scaffolder` jobs build use the same Gradle home, so the entry
  serves them too.

`scripts/ci/report-downloads.sh` ends each of these jobs: the run's page then says how many files the job downloaded
and how many came from the cache. A job that downloads many on every run needs something `check` doesn't.

When a repository answers a download with a 429 or a 5xx, or not at all, Gradle asks again up to six times, after 2, 4,
8, 16, 32 and 64 seconds (`systemProp.org.gradle.internal.repository.*` in `gradle.properties`). It retries only that
download. A missing file, a compile error or a failing test fails at once, and no job or task is ever run twice.

Need a new step? Write it as a ci task or a script, then call it. Need a new action? Read its source, add it to the
allowlist and pin it.

## Setting up a repository

Done once, by the owner, in the repository's settings:

1. **Branch protection of `main`:** require pull requests, and require the checks of `verify`: `workflows, Renovate,
   REUSE`, `ciCheck, ciAssemble`, `smoke / ciSmoke on an emulator`, `rule self-test` and `scaffolder`. Allow
   auto-merge, which Renovate's automerge needs. Allow squash merging only, with the pull request's title as the
   commit's subject: the release notes are made from the subjects of `main`, so only the title has to be a Conventional
   Commit (CONTRIBUTING.md).
2. **Renovate:** install the [Renovate GitHub app](https://github.com/apps/renovate) for the repository. It reads
   `renovate.json5`: grouped toolchain updates (`kotlin`, `agp`, `compose-multiplatform`, `androidx-room`), minor
   and patch updates merged once `verify` is green except for the toolchain groups and pre-releases, majors never,
   and Renovate's own image once a week (ADR-0029).
3. **Release secrets** (Settings → Secrets and variables → Actions):

   | Secret | Value |
   | :--- | :--- |
   | `SIGNING_KEYSTORE_BASE64` | the keystore, as `base64 -w0 release.jks` prints it |
   | `SIGNING_STORE_PASSWORD` | the keystore's password |
   | `SIGNING_KEY_ALIAS` | the alias of the key in it |
   | `SIGNING_KEY_PASSWORD` | the key's password |

4. **Private vulnerability reporting** (Settings → Advanced Security): SECURITY.md names it as the only channel for
   security reports (ADR-0037).
5. **Reported content** (Settings → Moderation options): accept reports from collaborators and prior contributors, at
   least. The Code of Conduct sends reports there, to the maintainers. GitHub offers it only for repositories that an
   organization owns; a repository of a personal account has no such setting, so create a free organization and
   transfer the repository to it first.
6. **Attestations:** GitHub attests releases of public repositories on every plan, but those of private and internal
   repositories only on GitHub Enterprise Cloud. On a private repository without it, `release` skips the attestation
   and publishes the rest.

## Running the jobs locally

```sh
scripts/ci/install-tool.sh actionlint     # once; prints the folder to put on the PATH
scripts/ci/lint-workflows.sh
scripts/ci/check-renovate.sh              # needs Docker or Podman
scripts/ci/reuse-lint.sh                  # needs reuse (pipx install reuse), Docker or Podman
./gradlew ciCheck ciAssemble              # packaging the desktop app opens its window for a moment
scripts/ci/gradle-with-display.sh ciAssemble   # the same with no display: needs xvfb-run and dbus-run-session
scripts/ci/check-configuration-cache.sh   # two short builds; the second must reuse the configuration cache
scripts/ci/check-agent-context.sh         # the AGENTS.md files; --no-gradle skips the task lookup
./gradlew ciDesktopKeyring                # Linux only: needs dbus-run-session and gnome-keyring
./gradlew ciDesktopSmoke                  # after ciAssemble; needs dbus-run-session, and a display or xvfb-run
./gradlew ciSmoke                         # with an emulator running; asks the probe first
scripts/ci/probe-anilist.sh; echo $?      # 0: AniList answers, 75: it doesn't, so a live test would be skipped
SKIP_ON_OUTAGE=false scripts/ci/probe-anilist.sh   # as before a release: 1 when AniList isn't answering
./gradlew ciWatch                         # asks AniList and AnimeThemes.moe for their live schemas; warns in an outage
./gradlew :core:network:checkLiveSchemaAnimeThemes   # only AnimeThemes.moe's
scripts/ci/selftest-rules.sh              # about five minutes
scripts/ci/check-scaffolder.sh            # a generated Feature, then ciCheck on it
```

`ciDesktopKeyring` tests the token store on a keyring and a session bus of its own, never on yours. On Debian or Ubuntu,
`sudo apt install dbus-daemon gnome-keyring` has all it needs. It stops with a message on Windows and macOS, where
`ciCheck` tests the store with a fake keyring.

`scripts/ci/install-tool.sh` installs Maestro, git-cliff and actionlint from their GitHub releases, checked against the
checksum file each release publishes. Their versions are pinned in the script and bumped by Renovate, as is the
`fsfe/reuse` image of `scripts/ci/reuse-lint.sh`.

## Porting to another forge

Rewrite the workflow files for the new forge. Each step maps to a command above. Two of the steps are GitHub's:

- **Release:** `scripts/ci/publish-release.sh` calls `gh release create`. Swap it for the forge's own release command.
- **Attestation:** `actions/attest` writes SLSA build provenance to GitHub. Drop it, or use the forge's equivalent.

Two scripts also write GitHub's files when GitHub runs them: `release-keystore.sh` writes `GITHUB_ENV`, and
`install-tool.sh` writes `GITHUB_PATH`. Elsewhere they print what to export instead.

## Adaptation points

- **Desktop packages:** `ciRelease` writes the Linux x64 `.deb`, `.rpm` and `.tar.gz` to `build/release/desktop/`
  (ADR-0045). Another system or architecture packages on its own runner: add a job that runs
  `./gradlew :app:desktop:ciRelease` there, on a display, which packaging needs: on Linux through
  `scripts/ci/gradle-with-display.sh`. `ciRelease` starts the app from the three Linux packages at its end
  (`checkDesktopPackages`), so leave that out on another system. It also runs `checkRelease` and
  `checkLiveSchema` first, so it needs the tag, the signing variables and an answer from AniList too.
  `publish-release.sh` publishes every file under `build/release/` and requires the six kinds it lists.
- **Emulator:** the smoke job runs API 35 with Google APIs. Change `api-level` to test another version, or add a
  matrix. The emulator wants about 7.2 GB free for its data partition, 6 GiB and a fifth, and checks it before it
  boots: some runners have less, and it then exits with "Not enough space to create userdata partition". The image
  raises a smaller `disk-size` or `-partition-size` back to 6 GiB, so `scripts/ci/free-disk-space.sh` deletes
  toolchains the job doesn't use first. If it reports too little space, add another to its list.
- **Required checks:** renaming a job changes its check's name, so update the branch protection with it. A job of
  `smoke.yml` is checked as `<calling job> / <its own name>`.
