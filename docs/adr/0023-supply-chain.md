# 0023. Supply chain: SBOM and attestation, no verification metadata

Status: accepted (2026-11-03), amended 2026-11-28 by ticket 19, 2026-12-22 and 2026-12-23 (all below)

## Context
Gradle dependency-verification metadata clashes with frequent Renovate updates.

## Decision
CycloneDX SBOM + `actions/attest-build-provenance` on release, wrapper validation via setup-gradle, actions pinned by SHA (updated by Renovate). No `verification-metadata.xml`.

## Consequences
Less tamper detection at resolve time, in exchange for frictionless updates.

## Amendment (2026-11-28): ticket 19
- **Attestation:** `release.yml` uses `actions/attest`. Since v4, `actions/attest-build-provenance` is only a wrapper of it, and its README points new workflows there. One provenance attestation covers every file in `build/release/`, the SBOM included; `sbom-path` takes one literal path, so there is no separate SBOM attestation. GitHub attests private and internal repositories only on Enterprise Cloud, so the step is skipped when the repository is private.
- **Allowlist and permissions:** besides SHA pinning, `scripts/ci/lint-workflows.sh` allows only the actions it lists, and wants top-level `permissions:` in every workflow, which jobs widen for themselves (`[AF-CI-02]`).
- **Gradle cache:** `gradle/actions/setup-gradle` defaults to a commercial caching service with its own terms. The workflows set `cache-provider: basic`, GitHub's own cache; the release builds with the cache off.
- **Other tools** (Maestro, git-cliff, actionlint) come from their GitHub releases through `scripts/ci/install-tool.sh`, checked against each release's own checksum file. Pinned hashes would stop Renovate from bumping the versions.

## Amendment (2026-12-22): reusable workflows of this repository
`[AF-CI-02]` lets a workflow use `./.github/workflows/<name>.yml` without the allowlist or a SHA. It comes from the same
commit, and `lint-workflows.sh` checks it like any other workflow (ADR-0019).

## Amendment (2026-12-23): a cache of downloads only, and a longer retry
Jobs failed on Maven Central's `429 Too Many Requests`, because setup-gradle's basic cache rarely served them:

- Its key is a hash of the build files and it has no fallback, so a pull request that changed one build script
  downloaded everything again, in four jobs at once.
- On `main` the first job to finish wrote the entry. That was mostly the smoke job, which never needs the test
  libraries, so the other jobs mostly downloaded those again, on `main` too.
- An entry held about 1 GB, build outputs included, and nearly every merge wrote one: ten filled the 10 GB that GitHub
  gives a repository.

So its cache is off, and `actions/cache/restore` and `actions/cache/save`, GitHub's own actions, join the allowlist. The
entry holds downloads only, `verify`'s `check` job on `main` is its only writer, and a job falls back to the newest
entry of the same Gradle version. docs/CI.md describes it. The release still builds without a cache.

`gradle.properties` makes Gradle's own retry of a failed download wait longer: seven attempts over about two minutes,
where the default is three over three seconds. A wrapper script that runs Gradle again was rejected: it would have to
guess from the log whether a download or a test failed. The two properties are internal to Gradle, so
`DownloadRetryTest` fails if an update drops them.

Dependency verification is unchanged: there is no `verification-metadata.xml`. A pull request can't write the entry that
`main` reads.
