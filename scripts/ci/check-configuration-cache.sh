#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Proves that the build still reuses its configuration cache with AboutLibraries' plugin in it, which upstream only
# partly supports (docs/adr/0076-open-source-licences-with-aboutlibraries.md): runs `checkLicences`, which builds both
# platforms' lists, twice, and expects the second run to skip the configuration.
#
#   scripts/ci/check-configuration-cache.sh
set -eu

cd "$(dirname "$0")/../.."
log=$(mktemp "${TMPDIR:-/tmp}/configuration-cache.XXXXXX")
trap 'rm -f "$log"' EXIT

# The first run stores an entry, or finds an earlier one.
run() { ./gradlew --configuration-cache --console=plain :app:shared:checkLicences >"$log" 2>&1; }
for attempt in first second; do
    if ! run; then
        cat "$log"
        echo "check-configuration-cache: the $attempt run failed." >&2
        exit 1
    fi
done
if ! grep -q '^Configuration cache entry reused\.$' "$log"; then
    grep -i 'configuration cache' "$log" >&2 || true
    echo "check-configuration-cache: a second, unchanged build didn't reuse the configuration cache. Fix: see the" \
        "reason above; after a bump of AboutLibraries, go back to the version before it." >&2
    exit 1
fi
echo "The second build reused the configuration cache."
