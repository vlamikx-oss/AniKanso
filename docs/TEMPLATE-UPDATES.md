# Template updates

How to merge later versions of the template into a project that `scripts/init-template.sh` made, with plain git
(ADR-0025). Git follows the files init renamed, so most conflicts are where your project changed the same lines; the
others are the files init deleted or reset, listed below.

`.template-version`, which init wrote, says where you started: the template's `version`, its `commit` (when you cloned
the template with its history), the `tree` of its files, and the names init replaced (`template_*`) with yours.

## Once: connect the template

```sh
git remote add template <the template repository's URL>
git fetch template --tags
. ./.template-version
```

Git has to know which template commit your project started from, or the first merge sees every file as added on both
sides. A clone of the template already has that commit in its history:

```sh
git merge-base --is-ancestor "$commit" HEAD && echo "Nothing to do."
```

A project made with GitHub's "Use this template", or from a download, doesn't. Find the commit by its files, then
record it as merged. That merge changes no file; it only tells git where the two histories meet:

```sh
start=$(git log template/main --format='%H %T' | awk -v tree="$tree" '$2 == tree { print $1; exit }')
git merge -s ours --allow-unrelated-histories -m "chore: record template $version as merged" "$start"
```

If `start` comes out empty, the template's history has no commit with exactly those files (you changed them before
running init). Take the release tag of `version` instead: `start=v$version`.

## Each update

On a branch, merge the template's `main` or one of its release tags:

```sh
git fetch template --tags
git switch -c template-update
git -c merge.renameLimit=20000 merge -X find-renames=30% template/main
```

Git counts a file as renamed when at least half of it is unchanged; init changed every package and import line, so a
short file can fall below that. `find-renames=30%` lowers the bar. A file git still misses shows as deleted by the
template and added by you, or the reverse: take the template's change into your renamed file by hand.

Resolve the conflicts as usual. These are particular to a template:

- **Files init deleted**: `scripts/init-template.sh`, `scripts/ci/check-init.sh`, `scripts/templates/init/`,
  `CHANGELOG.md` and the store changelogs in `fastlane/metadata/android/*/changelogs/`. The template's changes to them
  come back as "deleted by us": `git rm` them.
- **Files init reset**: `version.properties` and, without the sample, the store descriptions. Keep yours.

- **The sample, if init removed it.** The template's changes to its files come back as "deleted by us": `git rm` them.
  In files you both have, a new block between the sample's begin and end marker comments is the sample's: delete it
  with the markers, and keep each of the sample's "else" lines without its comment prefix. With the sample kept,
  delete only the marker lines and the "else" lines. `scripts/init-template.sh` in the template explains the markers.
- **The template repository's own blocks**, between its "template" begin and end markers, such as the CI jobs that
  test init: delete them with the markers.

## After the merge: rename what is new

Files the template added, and lines it changed, still carry the template's names. Rename them with the same rules
init used, the app ID first, then move the new sources to your package. This is POSIX sh, with no `sed -i`:

```sh
. ./.template-version
slug=$(printf '%s' "$name" | tr '[:upper:]' '[:lower:]')
path=$(printf '%s' "$package" | tr . /)
template_path=$(printf '%s' "$template_package" | tr . /)
quoted=$(printf '%s' "$template_package" | sed 's/\./\\./g')
rename_text() {
    sed -e "s/APPLICATION_ID = \"$quoted\"/APPLICATION_ID = \"$app_id\"/" \
        -e "s/APP_PACKAGE = \"$quoted\"/APP_PACKAGE = \"$app_id\"/" \
        -e "s/^appId: $quoted\$/appId: $app_id/" \
        -e "s/$quoted/$package/g" -e "s|$template_path|$path|g" \
        -e "s/$template_name/$name/g" -e "s/$template_slug/$slug/g"
}
for file in $(git grep -l -I -e "$template_slug" -e "$template_name" -- ':!.template-version'); do
    rename_text <"$file" >"$file.new" && cat "$file.new" >"$file" && rm "$file.new"
done
git ls-files | grep -e "$template_slug" -e "$template_name" | while IFS= read -r old; do
    new=$(printf '%s\n' "$old" | rename_text)
    mkdir -p "$(dirname "$new")" && git mv "$old" "$new"
done
```

Then check by hand what a rename can't know:

- **The app ID**, when it differs from the package: a new place that names it, beyond `APPLICATION_ID`,
  `APP_PACKAGE` and the Maestro `appId`, got the package; give it `app_id`.
- **The license**, after `--license gpl3`: new files with `SPDX-License-Identifier: GPL-3.0-or-later` become `GPL-3.0-or-later`.
- **The version**: `version.properties` is your app's. Keep yours where the template's changed.

Finish with `./gradlew spotlessApply ciCheck`, set `version` and `commit` in `.template-version` to the template's
version and the commit you merged (`git rev-parse template/main`), commit, and open the pull request.
