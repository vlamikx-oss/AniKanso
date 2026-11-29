#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Frees disk space on a GitHub-hosted runner before `./gradlew ciSmoke` starts the Android emulator. The emulator
# wants room for a 6 GiB data partition plus a fifth, about 7.2 GB, at the AVD, and checks it before it boots; some
# runners have less free. The partition can't be made smaller: the API 35 image raises any `disk-size` or
# `-partition-size` below 6 GiB back to it. So this deletes preinstalled toolchains the smoke job never uses.
#
#   scripts/ci/free-disk-space.sh
#
# It deletes system directories, so it runs only on GitHub Actions; on your own machine it refuses.
set -eu

if [ "${GITHUB_ACTIONS:-}" != true ]; then
    echo "free-disk-space.sh: this deletes the runner's preinstalled toolchains, so it runs only on GitHub Actions." >&2
    exit 2
fi

# The emulator's requirement, 7373 MB, with room for the APK, Maestro and the logs.
needed_mb=8192

free_mb() {
    df -Pm "$HOME" | awk 'NR == 2 { print $4 }'
}

echo "free-disk-space.sh: $(free_mb) MB free in $HOME before."
# .NET, Haskell, Swift, PowerShell and CodeQL. The Android SDK, the JDKs and Gradle stay.
sudo rm -rf /usr/share/dotnet /opt/ghc /usr/local/.ghcup /usr/share/swift /usr/local/share/powershell \
    /opt/hostedtoolcache/CodeQL
free=$(free_mb)
echo "free-disk-space.sh: $free MB free in $HOME after."
if [ "$free" -lt "$needed_mb" ]; then
    echo "free-disk-space.sh: the emulator needs about $needed_mb MB free, and only $free MB is. Fix: delete" \
        "another preinstalled toolchain the smoke job doesn't use, in this script." >&2
    exit 1
fi
