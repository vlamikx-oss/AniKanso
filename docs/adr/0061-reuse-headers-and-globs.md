# 0061. REUSE: headers on code, REUSE.toml for the rest

Status: accepted (2026-11-28), amended 2026-12-22 (below)

## Context
Every file must state its license and copyright in a form REUSE 3.3 reads (ADR-0001, §12), and `init-template.sh
--license gpl3` must be able to swap them all. Some files can't carry a comment (images, goldens, JSON, the wrapper
jar). Others are rewritten by tools that drop comments (Room schemas, baseline profiles, the downloaded GraphQL schema,
`./gradlew wrapper`, `init-template.sh` itself for `version.properties`) or by translators (`strings.xml`). Markdown
documents change often, and several quote SPDX lines as examples.

## Decision
- **Headers** on the code and configuration people write: Kotlin, Gradle scripts, the scaffolder's `.kt.template`
  files, shell scripts, YAML, TOML, Gradle properties, XML other than `strings.xml`, SVG, GraphQL operations and the
  dotfiles. Two SPDX lines, `SPDX-FileCopyrightText: The AniKanso contributors` and `SPDX-License-Identifier: GPL-3.0-or-later`, in
  the file's comment syntax. Spotless writes and checks the header of Kotlin files and Gradle scripts (`licenseHeader`
  in `Formatting.kt`), so `spotlessApply` fixes a new file and `ciCheck` fails without it.
- **`REUSE.toml`**, with `precedence = "override"`, for documents (`**/*.md`), translations, generated files, images,
  goldens, `fastlane/**`, `version.properties` and `.template-version`. The Code of Conduct is CC-BY-SA-4.0; the Gradle
  wrapper (`gradlew`, `gradlew.bat`, the jar and its properties) is Apache-2.0, as Gradle ships it. The Material Symbols
  drawables carry Google's Apache-2.0 header.
- **One collective copyright holder**, the contributors as git records them, with no year in the SPDX lines. LICENSE
  keeps the year its MIT text asks for. Spotless's header is exact, so a file has no other copyright line. Code taken from elsewhere keeps its own lines and license.
- **`scripts/ci/reuse-lint.sh`** runs `reuse lint`: the local tool, else the `fsfe/reuse` image (pinned by tag,
  bumped by Renovate) through Docker or Podman. The `lint` job of `verify` runs it, and `check-init.sh` runs it on both
  inits. It isn't a Gradle task in `ciCheck`: it needs Python or a container runtime, which `ciCheck` doesn't.
- `LICENSES/` holds MIT, Apache-2.0, CC-BY-SA-4.0 and GPL-3.0-or-later. The GPL text is there for the template's own
  copy in `scripts/templates/init/`; init deletes that copy, and with MIT it deletes `LICENSES/GPL-3.0-or-later.txt`,
  which nothing uses any more. Its `REUSE.toml` entry sits between `template:` markers.
- Lines that only quote SPDX tags, such as init's `sed` patterns, sit between `REUSE-IgnoreStart` and `REUSE-IgnoreEnd`.

## Consequences
`reuse lint` passes on the template and on both init results. A contributor can't add a personal copyright line to a
Kotlin file; the git history is the record of who wrote what. Init renames the holder with the rest of the template's
names, so an app's files say "The <Name> contributors". A file type that is neither headed nor covered fails
`reuse-lint.sh`, which names the fix. The `fsfe/reuse` image is pinned by tag, not digest, because Renovate's regex
manager here reads versions only.

## Amendment (2026-12-22): the Material Symbols icons are covered by path
The icon set of ADR-0074 is over a hundred vectors, committed almost as Google serves them. `REUSE.toml` marks them
Apache-2.0 by their name, `symbol_*.xml`, in place of a header in each. A drawable of our own in the same folder has
another name, and carries the project's header.
