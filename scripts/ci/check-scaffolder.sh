#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Proves that the scaffolder can't rot (ADR-0024). In a copy of the repository it first checks that
# scripts/new-feature.sh refuses what it can't generate and leaves the copy as it was. Then it generates a Feature
# with a screen, adds a second screen to that Feature, and runs `./gradlew ciCheck` on the result, which must be green
# with no edits.
#
#   scripts/ci/check-scaffolder.sh [Gradle arguments for ciCheck]
#
# The working tree isn't touched, but for crash reports of test JVMs in build/reports/crashes/.
# KEEP=1 keeps the copy for a look afterwards.
set -eu

repo=$(cd "$(dirname "$0")/../.." && pwd)
# A copy with one commit, so that `git status` shows whatever a refused run left behind.
work=$("$(dirname "$0")/copy-repo.sh" check-scaffolder)
cleanup() { if [ "${KEEP:-0}" = 1 ]; then echo "Kept $work"; else rm -rf "$work"; fi; }
trap cleanup EXIT
cd "$work"

# The copy goes with this script, so a crashed test JVM reports to the working tree's folder, which CI uploads.
export ANIKANSO_CRASH_REPORTS="$repo/build/reports/crashes"

failures=0
fail() { echo "FAIL  $*"; failures=$((failures + 1)); }

# refuse <text the message must contain> <arguments…>: the scaffolder must exit with an error that says so, and
# change nothing.
refuse() {
    expected=$1
    shift
    if scripts/new-feature.sh "$@" >.refused 2>&1; then
        fail "new-feature.sh $* was accepted; it must be refused with '$expected'."
    elif ! grep -qF -- "$expected" .refused; then
        fail "new-feature.sh $* was refused without '$expected':"
        cat .refused
    fi
    rm -f .refused
    if [ -n "$(git status --porcelain)" ]; then
        fail "new-feature.sh $* changed the repository although it was refused:"
        git status --porcelain
        git reset -q --hard && git clean -qfd
    fi
}

refuse "Usage: scripts/new-feature.sh <feature> [--screen <Screen>]"
refuse "Unknown option --bogus" demo --bogus
refuse "The Feature name 'Demo' isn't lowercase letters and digits" Demo
refuse "The Feature name 'user-profile' isn't lowercase letters and digits" user-profile
refuse "The Feature name 'object' is a Kotlin keyword" object
refuse "The screen name 'demo' isn't PascalCase" demo --screen demo
refuse "Feature 'settings' already exists" settings
refuse "Screen 'Settings' already exists in Feature 'settings'" settings --screen Settings

# Run directly, so a lost executable bit fails here as it would for an agent.
scripts/new-feature.sh demo --screen Demo
scripts/new-feature.sh demo --screen DemoDetail

if [ "$failures" -ne 0 ]; then
    echo "$failures check(s) of the scaffolder failed."
    exit 1
fi

./gradlew ciCheck "$@"
