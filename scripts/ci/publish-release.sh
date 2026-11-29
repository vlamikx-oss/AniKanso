#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Publishes the GitHub Release of a tag: the notes are git-cliff's section for that version (cliff.toml), and the
# files are everything `./gradlew ciRelease` put under build/release/ (ADR-0020: GitHub Releases only, no store).
#
#   scripts/ci/publish-release.sh
#
# The tag is RELEASE_TAG, or the one a GitHub Actions run was pushed for; HEAD must be that tag. gh reads GH_TOKEN.
# GIT_CLIFF names the binary when git-cliff isn't on the PATH. DRY_RUN=1 writes the notes and prints the gh command
# instead of running it.
set -eu

repo=$(cd "$(dirname "$0")/../.." && pwd)
cd "$repo"
tag=${RELEASE_TAG:-}
if [ -z "$tag" ] && [ "${GITHUB_REF_TYPE:-}" = tag ]; then tag=${GITHUB_REF_NAME:-}; fi
if [ -z "$tag" ]; then
    echo "publish-release.sh: no tag; set RELEASE_TAG=v<versionName>, or run it for a pushed tag." >&2
    exit 2
fi
if [ "$(git rev-parse -q --verify "refs/tags/$tag^{commit}" || true)" != "$(git rev-parse HEAD)" ]; then
    echo "publish-release.sh: HEAD isn't the tag $tag; check out $tag first." >&2
    exit 2
fi

# Every release file, one per line. Each platform's folder holds only what ships.
files=$(find build/release -mindepth 2 -maxdepth 2 -type f 2>/dev/null | sort)
for kind in apk aab cdx.json deb rpm tar.gz; do
    found=0
    for file in $files; do
        case "$file" in *."$kind") found=1 ;; esac
    done
    if [ "$found" = 0 ]; then
        echo "publish-release.sh: no .$kind under build/release; run ./gradlew ciRelease first." >&2
        exit 1
    fi
done

cliff=${GIT_CLIFF:-git-cliff}
if ! command -v "$cliff" >/dev/null 2>&1; then
    echo "publish-release.sh: git-cliff isn't installed (scripts/ci/install-tool.sh git-cliff), or set GIT_CLIFF." >&2
    exit 1
fi
notes=build/release/notes.md
"$cliff" --current --strip all -o "$notes"
[ -s "$notes" ] || echo "Small fixes and improvements." >"$notes"

# The file names hold no spaces: <applicationId>-<versionName>.<kind>, and
# <applicationId>-<versionName>-linux-x64.<kind> for the desktop.
# shellcheck disable=SC2086
set -- gh release create "$tag" --verify-tag --title "$tag" --notes-file "$notes" $files
if [ "${DRY_RUN:-0}" = 1 ]; then
    echo "publish-release.sh: DRY_RUN, so not run: $*"
    cat "$notes"
else
    "$@"
fi
