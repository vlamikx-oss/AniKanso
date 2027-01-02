#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Starts the desktop app once from each release package, unpacked: the .deb, the .rpm and the .tar.gz. The JVM must
# accept the AOT cache there, which it refuses when a package changed a JAR or its timestamp (ADR-0077). Otherwise
# scripts/ci/desktop-smoke.sh fails with [AF-RELEASE-06]. The .deb and the .rpm must also have the launcher entry that
# the app names in its notifications, or those lose their icon (ADR-0071). `./gradlew ciRelease` runs this on the files it built.
#
#   scripts/ci/desktop-packages.sh <folder with one .deb, .rpm and .tar.gz> <work folder>
#
# Nothing is installed. It needs dpkg-deb, rpm2cpio and cpio (apt install dpkg rpm cpio), and what desktop-smoke.sh does.
set -eu

if [ "$#" -ne 2 ] || [ ! -d "$1" ]; then
    echo "usage: $0 <folder with one .deb, .rpm and .tar.gz> <work folder>" >&2
    exit 2
fi
for tool in dpkg-deb rpm2cpio cpio; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "desktop-packages: $tool isn't installed. Fix: apt install dpkg rpm cpio, or dnf install dpkg cpio." >&2
        exit 1
    fi
done
packages=$(cd "$1" && pwd)
rm -rf "$2"
mkdir -p "$2"
work=$(cd "$2" && pwd)
scripts=$(cd "$(dirname "$0")" && pwd)

for kind in deb rpm tar.gz; do
    package=$(find "$packages" -maxdepth 1 -type f -name "*.$kind")
    if [ ! -f "$package" ]; then
        echo "desktop-packages: $packages doesn't hold exactly one .$kind; build it with ./gradlew ciRelease." >&2
        exit 2
    fi
    echo "desktop-packages: unpacking $package"
    root="$work/$kind"
    mkdir "$root"
    # Where each package has the app folder. Each tool gives the files the timestamps the package has for them.
    case "$kind" in
        deb)
            app="$root/opt/anikanso"
            dpkg-deb -x "$package" "$root"
            ;;
        rpm)
            app="$root/opt/anikanso"
            (cd "$root" && rpm2cpio "$package" | cpio -idm --quiet)
            ;;
        tar.gz)
            app="$root/AniKanso"
            tar -xzf "$package" -C "$root"
            ;;
    esac
    # The name is LAUNCHER_ENTRY in DBusSessionBus.kt. The .tar.gz has no entry.
    if [ "$kind" != tar.gz ] && [ ! -f "$app/lib/anikanso-AniKanso.desktop" ]; then
        echo "desktop-packages: $package has no launcher entry anikanso-AniKanso.desktop. Fix: give LAUNCHER_ENTRY in" \
            "DBusSessionBus.kt the name of the one in lib/, and docs/RELEASING.md too." >&2
        exit 1
    fi
    "$scripts/desktop-smoke.sh" --once "$app" "$work/smoke-$kind"
    # An unpacked app takes a few hundred MB.
    rm -rf "$root"
done
echo "desktop-packages: the app drew Home from the .deb, the .rpm and the .tar.gz, each with its AOT cache."
