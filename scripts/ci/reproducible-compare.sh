#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Checks that the release APK is reproducible (ADR-0034): builds it a second time, in a copy of the source tree at
# another path and without Gradle's build cache, and compares it with the APK given, the way a store that rebuilds
# from source verifies a release. `./gradlew ciRelease -Panikanso.reproducible=true` runs it through
# `checkReproducibleRelease`.
#
#   scripts/ci/reproducible-compare.sh <release APK>
#
# A signed APK is compared with apksigcopier (pip install apksigcopier), which checks that its signature fits the
# second, unsigned build. An unsigned APK is compared byte for byte. Both need apksigner, from the Android build tools
# when it isn't on the PATH. Fails with [AF-RELEASE-04] when the APKs differ, and keeps the second build to look at.
set -eu

if [ "$#" -ne 1 ] || [ ! -f "$1" ]; then
    echo "usage: $0 <release APK>, built with -Panikanso.reproducible=true" >&2
    exit 2
fi
first=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
root=$(cd "$(dirname "$0")/../.." && pwd)

. "$root/scripts/ci/android-sdk.sh"
if ! put_apksigner_on_path; then
    echo "reproducible-compare: apksigner is missing. Set ANDROID_HOME or put the build tools on the PATH." >&2
    exit 1
fi
signed=false
apksigner verify "$first" >/dev/null 2>&1 && signed=true
if [ "$signed" = true ] && ! command -v apksigcopier >/dev/null 2>&1; then
    echo "reproducible-compare: apksigcopier is missing. Install it: pip install apksigcopier" >&2
    exit 1
fi

work=$(mktemp -d "${TMPDIR:-/tmp}/anikanso-reproducible.XXXXXX")
copy="$work/source"
mkdir "$copy"
# Only a match deletes the copy; after a failure it is kept to look at.
keep() { echo "reproducible-compare: the second build is kept in $copy" >&2; }
trap keep EXIT

# The tracked and new files, as a commit of the working tree would hold them, without any build output. Outside a
# git checkout, such as a source archive, everything but the build folders.
if (cd "$root" && git rev-parse --is-inside-work-tree >/dev/null 2>&1); then
    (cd "$root" && git ls-files -z --cached --others --exclude-standard) |
        (cd "$root" && tar -cf - --null -T -) | tar -xf - -C "$copy"
else
    (cd "$root" && tar -cf - --exclude=./build --exclude='*/build' --exclude=./.gradle --exclude=./.kotlin .) |
        tar -xf - -C "$copy"
fi
# The SDK path, which Git ignores, when ANDROID_HOME doesn't give it.
[ -f "$root/local.properties" ] && cp "$root/local.properties" "$copy/"

echo "reproducible-compare: building the release again in $copy"
# Unsigned, and without the signing secrets: a signed first APK lends its signature for the compare. The first build's
# Gradle JVM still holds about 3 GB while it waits, so this build gets one JVM of 2 GB, which exits afterwards, and
# compiles Kotlin in it: two of each at 4 GB don't fit in a private repository's runner (7 GB).
(cd "$copy" && unset SIGNING_STORE_FILE SIGNING_STORE_PASSWORD SIGNING_KEY_ALIAS SIGNING_KEY_PASSWORD &&
    ./gradlew --no-daemon -Dorg.gradle.jvmargs="-Xmx2g -Dfile.encoding=UTF-8" \
        -Pkotlin.compiler.execution.strategy=in-process --no-build-cache --no-configuration-cache \
        -Panikanso.reproducible=true :app:android:assembleRelease)
second="$copy/app/android/build/outputs/apk/release/android-release-unsigned.apk"

if [ "$signed" = true ]; then
    apksigcopier compare --unsigned "$first" "$second" && same=true || same=false
else
    cmp -s "$first" "$second" && same=true || same=false
fi
if [ "$same" = true ]; then
    trap - EXIT
    rm -rf "$work"
    echo "reproducible-compare: the APKs match."
    exit 0
fi
echo "[AF-RELEASE-04] a second build of the release APK differs from the first, at $second." \
    "Fix: diffoscope '$first' '$second' shows where; keep that difference, such as a time stamp or an absolute" \
    "path, out of the APK. Why: docs/adr/0034-reproducible-builds.md" >&2
exit 1
