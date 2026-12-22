# 0019. GitHub Actions only, forge-portable by design

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0040, amended twice 2026-12-22 (below)

## Context
Most apps built from the template live on GitHub. Multi-forge YAML would be untested and rot.

## Decision
Ship only `.github/workflows/{verify,release}.yml` using `setup-gradle`. All logic lives in `./gradlew ci*` and `scripts/ci/*.sh`. `scripts/ci/lint-workflows.sh` allowlists `uses:` and restricts `run:` to those entry points. No Forgejo, GitLab or Woodpecker files.

## Consequences
Porting means rewriting thin wrappers (stated in `docs/CI.md`). §0 reads "GitHub-first, forge-portable by design".

## Amendment (2026-12-22): a third workflow, `watch.yml`
`.github/workflows/watch.yml` joins `verify.yml` and `release.yml`. It runs `./gradlew ciWatch` on `main` every Monday
at 05:00 UTC, and by hand. What it checks can fail without any commit, because it depends on AniList (ADR-0031,
ADR-0078). It is as thin as the other two.

## Amendment (2026-12-22): a reusable workflow, `smoke.yml`
`.github/workflows/smoke.yml` holds the emulator smoke job, which the other three workflows call (ADR-0060).
`lint-workflows.sh` lets a workflow use another one of this repository without a commit SHA: it comes from the same
commit and is linted itself.
