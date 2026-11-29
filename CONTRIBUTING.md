# Contributing

Thank you for helping. This page is what a pull request needs to be accepted the first time. Everyone who takes part
follows the [Code of Conduct](CODE_OF_CONDUCT.md). Security issues go through [SECURITY.md](SECURITY.md), never a
public issue.

## Setup

- JDK 25 and the Android SDK, as the [README](README.md#build) says. Gradle brings everything else.
- Use whatever editor, IDE or coding agent you like. For agents, `AGENTS.md` is the entry point and `.agents/skills/`
  holds the project's skills; `scripts/install-skills.sh` adds the Android skills. If your agent looks elsewhere,
  point it there from a file of your own that git ignores, such as one listed in `.git/info/exclude` (ADR-0039).

## How work flows

- Trunk-based: `main` is always releasable. Branch from it, keep the branch short-lived and open a pull request
  against it. CI (`verify`) must be green before a merge; [docs/CI.md](docs/CI.md) explains each job and how to run it
  locally.
- One concern per pull request. A bug or a feature starts as an issue, through the issue forms, unless it's small.
- Decisions that change the architecture, add a dependency or change a recorded decision get an ADR in `docs/adr/`.

## Commits

Pull requests are squash-merged: all the commits of a pull request become one commit on `main`, and the pull
request's title becomes that commit's message. So your branch's commits can say whatever helps you, with no sign-off
or trailer (ADR-0062), and only the **title** follows [Conventional Commits](https://www.conventionalcommits.org/):
`type(scope): what changed`, in the imperative, such as `fix(characters): keep the scroll position after a refresh`.
Not sure? A maintainer fixes the title before merging. The types are `feat`, `fix`, `perf`, `refactor`, `docs`,
`test`, `build`, `ci`, `chore` and `revert`; a `!` after the type, or a `BREAKING CHANGE:` footer, marks a breaking
change. The release notes come from them (git-cliff, `cliff.toml`): `feat` is Added, `fix` is Fixed, `perf` and
breaking changes are Changed, `revert` is Removed and `fix(security)` is Security.

By opening a pull request you agree that your contribution is licensed under the project's license, as GitHub's
terms of service say for public repositories. There is no CLA.

## Definition of done

The pull request template repeats this list:

- `./gradlew ciCheck` is green locally.
- You reviewed every line, ran `ciCheck` and are accountable for the change.
- New or changed screens have `@FormFactorPreviews` and recorded Roborazzi goldens, and you reviewed their diff.
- User-facing strings are in the module's resources, not in the code.
- The pull request's title follows Conventional Commits, such as `fix(characters): keep the scroll position`.
- An ADR exists if a dependency was added or a recorded decision changed.
- Experimental APIs: prefer the design system's components; any `@OptIn` is fine where an API needs it (ADR-0014).

A failing check prints a rule ID, the fix and the ADR behind it ([docs/RULES.md](docs/RULES.md)).

## License headers

Every file states its license and copyright, as the [REUSE specification](https://reuse.software/) asks
(ADR-0061). A file you write starts with the SPDX header in its comment syntax:

<!-- REUSE-IgnoreStart -->
```kotlin
// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later
```

In a shell script it goes after the `#!` line; in XML, after the `<?xml …?>` line, as `<!-- … -->` comments; in YAML,
TOML and properties files, as `#` comments. `./gradlew spotlessApply` writes it into Kotlin files and Gradle scripts,
and `spotlessCheck` fails without it. The copyright belongs to the contributors together, as git history records
them, so a file has no copyright line of its own. Documents, translations, generated files and binaries have no header;
`REUSE.toml` covers them by path. Code taken from elsewhere keeps its own copyright and license: give it its own
`SPDX-FileCopyrightText` and `SPDX-License-Identifier`, and add the license text to `LICENSES/`.
<!-- REUSE-IgnoreEnd -->

`scripts/ci/reuse-lint.sh` checks the whole repository, as CI does. It needs the reuse tool (`pipx install reuse`),
Docker or Podman.

## Translations

Each module keeps its own strings, in `src/commonMain/composeResources/values/strings.xml`, in English (ADR-0015). A
translation is the same file in `values-<language>/`, such as `values-de/`, with the same names. Android's own
resources (`app/android/src/main/res/`) get the language too, so that Android offers it: `./gradlew checkLocales`
fails when the two disagree (`[AF-L10N-01]`). Translations through a hosted Weblate follow once the owner sets it up.
