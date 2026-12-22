# 0029. Renovate via the Mend app with selective automerge

Status: accepted (2026-11-03), amended 2026-11-28 by ticket 19 (below)

## Context
Newest-stable policy needs frequent updates. Coupled toolchain groups break builds.

## Decision
`renovate.json5`: `config:recommended`, stable only. Groups `kotlin` (Kotlin+KSP+Metro), `agp`, `compose-multiplatform`, `androidx-room`. Dependency Dashboard on. Automerge minor/patch on green `verify`, except the kotlin/agp/CMP groups and pre-releases. Majors are never automerged.

## Consequences
Low-risk updates land unattended. Coupled updates get human review.

## Amendment (2026-11-28): ticket 19
- Automerge also takes `pin` and `digest` updates: the commit SHAs of the GitHub Actions (ADR-0023), which `helpers:pinGitHubActionDigests` keeps current.
- "Stable only" holds for every dependency on a stable version. One still on a pre-release, such as detekt 2.0 (ADR-0017), is offered newer pre-releases, which is how it reaches a stable one; those are never automerged.
- The CI scripts' tool versions are bumped through a regex manager over their `# renovate:` comments.

## Amendment (2026-11-29): the validator runs in Renovate's image
- `scripts/ci/check-renovate.sh` runs `renovate-config-validator` in the pinned `ghcr.io/renovatebot/renovate` image
  through Docker or Podman, not through `npx`: the runner's Node.js was older than Renovate supports, and installing
  Renovate from npm on every run printed engine and deprecation warnings.

## Amendment (2026-12-12): Renovate's image once a week
- The `ghcr.io/renovatebot/renovate` image releases several times a week, and each release was a pull request of its
  own. Its updates now wait for Monday before 04:00 UTC (`schedule`), so there is at most one a week. Only
  `check-renovate.sh` runs the image, so a week behind costs nothing.

## Amendment (2026-12-12): AniKanso leaves the template's dependencies to template updates
- Renovate opens no pull request here for a dependency the template also has: each template update brings it, and
  Renovate here would only open the same update a second time. A fix in one of them waits for the next template update.
- It updates only `gradle/app.versions.toml`, a second version catalog, created with the first library AniKanso has and
  the template doesn't.

## Amendment (2026-12-22): the app's catalog exists
- `gradle/app.versions.toml` holds `kotlinx-datetime`, the first library the template doesn't have. Build scripts read
  the catalog as `appLibs`.
- A library whose version has to match one of the template's stays in `gradle/libs.versions.toml` and shares its
  version entry, because one catalog can't refer to another's. `apollo-ast` does: it moves
  with Apollo. So does `datastore-tink`, with DataStore.
