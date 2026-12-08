# 0025. init-template.sh and git-merge template updates

Status: accepted (2026-11-03)

## Context
Projects must rename in one step and still pull later template fixes. Copier would add Python.

## Decision
`init-template.sh --name --package [--app-id] [--license gpl3] [--remove-sample]` rewrites packages, app ID and names, keeps the sample by default, deletes itself, writes `.template-version` and makes one commit. Updates are done with `git remote add template` + `git merge` (`docs/TEMPLATE-UPDATES.md`).

## Consequences
CI runs init with and without `--remove-sample` and then `ciCheck`. Conflicts appear only where a project diverged.

- Built in ticket 22 as POSIX sh, like the scaffolder (ADR-0024). It checks every argument before writing anything and
  refuses a working tree with changes, so the commit (`chore: init <Name> from the template`, signed off) holds only
  its own. Without git history it runs `git init` first.
- `--name` is one PascalCase word of 2 to 20 characters: the shown name (Android label, window title, launcher entry,
  store title), the class prefix (`NotesTheme`) and, lowercased, the Linux package, deep-link scheme, data folder,
  convention plugin IDs and Gradle properties. A name with spaces would also name the app folder and its start
  script. The package is at most 40 characters and the app ID 60; no segment may be a Kotlin or Java keyword.
  `scripts/ci/check-init.sh` runs at those limits, and init runs `spotlessApply`, which wraps the lines they lengthen.
- The app ID is `APPLICATION_ID` in `build-logic`, beside `BASE_PACKAGE`. It names the desktop release files too.
- Files that differ without the sample mark the sample's lines with begin and end marker comments, and give the lines
  that replace them as comments of their own; the template repository's own lines (the two CI jobs) have markers of
  their own. The script's header names them. Init leaves no marker either way. Files only the sample needs (the
  Feature, its Room entities and schemas, its migration test, its baseline-profile journey) are deleted by path.
  Without the sample, Settings is the first screen, the database starts at version 1 with `remote_keys`, the smoke
  flow waits for Settings, and the store listing gets a one-line placeholder. `core:network` keeps the sample's
  endpoints until the app points it at its own API.
- The rule self-test plants its violations in Settings only, so it passes without the sample.
- `.template-version` is `key=value`: the template's `version`, `commit` and files' `tree` (which finds the template
  commit after GitHub's "Use this template", which drops the history), the new names and the replaced ones, the
  license and whether the sample stayed. The app starts at version 0.1.0 without the template's changelogs.
- `--license gpl3` copies the GPL text from `scripts/templates/init/` to LICENSE, replaces `LICENSES/MIT.txt`, and turns
  every MIT SPDX identifier (headers and `REUSE.toml`) and the RPM license into `GPL-3.0-or-later`. With MIT it
  deletes `LICENSES/GPL-3.0-or-later.txt`, which only the template's copy of the GPL text used. `check-init.sh` runs
  `reuse lint` on both results (amended 2026-11-28, ADR-0061; it planted a stand-in until the REUSE data existed).
- `docs/TEMPLATE-UPDATES.md` records the template commit as merged once (`git merge -s ours`) when the project has no
  template history, then merges `template/main` with rename detection and renames what the merge brought in.
