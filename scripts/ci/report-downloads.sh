#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Says how many dependency files this CI job downloaded and how many came from the cache, so that a cache that no
# longer serves a job shows before Maven Central's rate limit does (ADR-0023, docs/CI.md). It fails nothing.
#
#   scripts/ci/report-downloads.sh
#
# A restored file keeps the time it was first downloaded. A file this job downloaded is newer than the checkout, whose
# gradlew stands for it, so on your own machine the numbers mean nothing.
set -eu

repo=$(cd "$(dirname "$0")/../.." && pwd)
gradle_home=${GRADLE_USER_HOME:-$HOME/.gradle}

# The files Gradle keeps by module, and the Android jars Robolectric fetches itself, past Gradle.
files() {
    for folder in "$gradle_home/caches/modules-2/files-2.1" "$HOME/.m2/repository/org/robolectric"; do
        [ ! -d "$folder" ] || find "$folder" -type f "$@"
    done
}
# <number of files> <MB>
total() { tr '\n' '\0' | xargs -0 -r stat -c %s | awk '{ bytes += $1 } END { printf "%d %d\n", NR, bytes / 1048576 }'; }

downloaded=$(files -newer "$repo/gradlew" | total)
cached=$(files ! -newer "$repo/gradlew" | total)
report="${downloaded% *} dependency files downloaded (${downloaded#* } MB), ${cached% *} from the cache (${cached#* } MB)"
echo "$report"
echo "The first 40 downloaded:"
files -newer "$repo/gradlew" | sed 's|.*/files-2\.1/||; s|.*/\.m2/repository/||' | sort | sed -n '1,40p'
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    printf '%s: %s.\n' "${GITHUB_JOB:-job}" "$report" >>"$GITHUB_STEP_SUMMARY"
fi
