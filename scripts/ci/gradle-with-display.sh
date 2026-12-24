#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Runs Gradle with a virtual display and a D-Bus session of its own. Packaging the desktop app starts it once, to train
# its AOT cache (docs/adr/0077-performance-budget.md), and that needs a display, which CI's runners and containers lack.
#
#   scripts/ci/gradle-with-display.sh <Gradle's arguments>        for example: ciAssemble
#
# It needs xvfb-run (apt install xvfb) and dbus-run-session (apt install dbus-daemon). In a desktop session, plain
# `./gradlew` packages too: the app then opens on your display for a moment.
set -eu

if [ "$#" -eq 0 ]; then
    echo "usage: $0 <Gradle's arguments, such as ciAssemble>" >&2
    exit 2
fi
for tool in xvfb-run dbus-run-session; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "gradle-with-display: $tool isn't installed. Fix: apt install xvfb dbus-daemon, or" \
            "dnf install xorg-x11-server-Xvfb dbus-daemon." >&2
        exit 1
    fi
done
cd "$(dirname "$0")/../.."
exec dbus-run-session -- xvfb-run --auto-servernum --server-args="-screen 0 1280x800x24" ./gradlew "$@"
