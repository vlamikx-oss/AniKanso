#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Explains a failed build in the `[AF-…]` format (ADR-0035).
#
#   ./gradlew ciCheck 2>&1 | tee build.log; scripts/ci/explain-failure.sh build.log
#   ./gradlew assembleDebug 2>&1 | scripts/ci/explain-failure.sh
#
# Prints the `[AF-…]` lines the build printed itself, then a line for each third-party error it knows, which can't
# print an ID itself. docs/RULES.md lists the IDs. Exits 1 when the log holds nothing it can explain.
set -eu

log=$(mktemp)
explained=$(mktemp)
trap 'rm -f "$log" "$explained"' EXIT
cat "${1:--}" >"$log"

# The checks' own messages, once each.
grep -o '\[AF-[A-Z0-9]*-[0-9]*\].*' "$log" | sort -u >>"$explained" || true

# The manifest merger, when a library needs a higher minSdk than the catalog's. checkMinSdkFloor runs before it and
# fails first, unless it was skipped.
#   uses-sdk:minSdkVersion 23 cannot be smaller than version 24 declared in library [g:a:v] …
sed -n 's/.*uses-sdk:minSdkVersion \([0-9][0-9]*\) cannot be smaller than version \([0-9][0-9]*\) declared in library \[\([^]]*\)\].*/\1 \2 \3/p' "$log" |
    sort -u |
    while read -r current required library; do
        printf '%s\n' "[AF-BUILD-01] android-minSdk $current is below the minSdk $required that $library needs, at gradle/libs.versions.toml. Fix: raise android-minSdk in gradle/libs.versions.toml from $current to $required (required by $library). Why: docs/adr/0004-derived-minsdk.md"
    done >>"$explained"

# The merger suggests tools:overrideLibrary in the same message; the rules forbid it.
if grep -q 'or use tools:overrideLibrary=' "$log"; then
    printf '%s\n' "[AF-BUILD-02] the manifest merger's error suggests tools:overrideLibrary, which the rules forbid, at the merger's Suggestion in the log. Fix: don't add it; raise android-minSdk in gradle/libs.versions.toml instead. Why: docs/adr/0004-derived-minsdk.md" >>"$explained"
fi

if [ ! -s "$explained" ]; then
    echo "explain-failure: nothing in the log matches a known failure. Read the first 'What went wrong' above." >&2
    exit 1
fi
cat "$explained"
