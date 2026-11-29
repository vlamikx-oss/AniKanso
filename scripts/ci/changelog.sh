#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Writes the changelogs of the version in version.properties from the Conventional Commits, with git-cliff
# (ADR-0022, ADR-0032):
#
#   CHANGELOG.md                                                      every version, Keep a Changelog (cliff.toml)
#   fastlane/metadata/android/en-US/changelogs/<versionCode>.txt      this version only, plain text for the stores
#
#   scripts/ci/changelog.sh
#
# Run it after bumping version.properties and before tagging; docs/RELEASING.md has the whole order. Once the tag
# v<versionName> exists, it writes the same files from the commits up to that tag. GIT_CLIFF names the binary when
# git-cliff isn't on PATH.
set -eu

repo=$(cd "$(dirname "$0")/../.." && pwd)
cd "$repo"
cliff=${GIT_CLIFF:-git-cliff}
if ! command -v "$cliff" >/dev/null 2>&1; then
    echo "changelog.sh: git-cliff isn't installed. Install it (https://git-cliff.org/docs/installation) or set GIT_CLIFF." >&2
    exit 1
fi

property() { sed -n "s/^$1=//p" version.properties | tr -d '\r'; }
name=$(property versionName)
code=$(property versionCode)
tag="v$name"

# Before tagging, the unreleased commits become the new version; after it, the commits up to the tag are that version.
if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
    pattern='v[0-9]*.[0-9]*.[0-9]*'
    previous=$(git describe --tags --abbrev=0 --match "$pattern" "$tag^" 2>/dev/null || true)
    full_args=""
    # git-cliff takes a range, not a single tag. The first tag has no range start, so it is read as the latest tag,
    # which it is only while HEAD reaches no later one.
    if [ -n "$previous" ]; then
        this_args="$previous..$tag"
    elif [ "$(git describe --tags --abbrev=0 --match "$pattern" HEAD)" = "$tag" ]; then
        this_args="--latest"
    else
        echo "changelog.sh: $tag is the first release, and HEAD is past a later one. Check out $tag and run it again." >&2
        exit 1
    fi
else
    full_args="--tag $tag"
    this_args="--tag $tag --unreleased"
fi

raw=$(mktemp)
lines=$(mktemp)
trap 'rm -f "$raw" "$lines"' EXIT

# Keep a Changelog, without the blank lines git-cliff leaves at the end. The output goes through a file, not a pipe,
# so a failing git-cliff stops the script.
# shellcheck disable=SC2086 # The arguments are split on purpose.
"$cliff" $full_args -o "$raw"
awk '{ line[NR] = $0 } END { n = NR; while (n > 0 && line[n] == "") n--; for (i = 1; i <= n; i++) print line[i] }' \
    "$raw" >CHANGELOG.md

# The store changelog: one line per change, no headings. The stores show at most 500 characters, so
# lines that don't fit are dropped and the last one says so.
store_dir=fastlane/metadata/android/en-US/changelogs
store="$store_dir/$code.txt"
mkdir -p "$store_dir"
body='{% for group, commits in commits | group_by(attribute="group") %}{% for commit in commits %}- {{ commit.message | split(pat="\n") | first | upper_first }}
{% endfor %}{% endfor %}'
# shellcheck disable=SC2086
"$cliff" $this_args --strip all --body "$body" -o "$raw"
sed '/^$/d' "$raw" >"$lines"
[ -s "$lines" ] || echo "- Small fixes and improvements" >"$lines"

limit=500
more="- And more changes"
chars() { printf '%s' "$1" | LC_ALL=C.UTF-8 wc -m | tr -d ' '; }
text=""
truncated=0
while IFS= read -r line; do
    candidate=${text:+$text
}$line
    # Room is kept for the last line, in case a later line doesn't fit.
    if [ "$(chars "$candidate
$more")" -gt "$limit" ]; then
        truncated=1
        break
    fi
    text=$candidate
done <"$lines"
[ "$truncated" = 1 ] && text=${text:+$text
}$more
printf '%s\n' "$text" >"$store"

echo "Wrote CHANGELOG.md and $store for $tag ($(chars "$text") characters)."
