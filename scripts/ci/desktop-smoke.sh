#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# The desktop smoke test: starts the packaged app, with its bundled Java runtime, on a virtual display with
# `--smoke-test`. The app must draw Home, print the line below and exit with code 0; otherwise this fails with
# [AF-RELEASE-06]. It catches what only the package shows, such as a Java module missing from the runtime.
# `./gradlew ciDesktopSmoke` builds the app folder and runs it; why: docs/adr/0049-desktop-testing.md.
#
#   scripts/ci/desktop-smoke.sh <app folder, with bin/<start script>> <work folder>
#
# The display is xvfb-run's (apt install xvfb); without it, the display DISPLAY names. The app keeps its files in the
# work folder, never in the user's own, and gets a D-Bus session of its own from dbus-run-session (apt install
# dbus-daemon). SMOKE_TIMEOUT (default 120) is how many seconds the app gets.
set -eu

if [ "$#" -ne 2 ] || [ ! -d "$1" ]; then
    echo "usage: $0 <app folder, with bin/<start script>> <work folder>" >&2
    exit 2
fi
app=$(cd "$1" && pwd)
work=$2
# The app's start script, the one file in bin/: the app folder Gradle builds, or /opt/anikanso after installing.
launcher=$(find "$app/bin" -maxdepth 1 -type f -perm -u+x 2>/dev/null | head -n 2)
if [ -z "$launcher" ] || [ "$(printf '%s\n' "$launcher" | wc -l)" -ne 1 ]; then
    echo "desktop-smoke: $app/bin doesn't hold exactly one start script; build the app folder with" \
        "./gradlew :app:desktop:ciAssemble." >&2
    exit 2
fi
seconds=${SMOKE_TIMEOUT:-120}
case "$seconds" in
    '' | *[!0-9]* | 0*)
        echo "desktop-smoke: SMOKE_TIMEOUT is '$seconds'; set it to a positive whole number of seconds." >&2
        exit 2
        ;;
esac
# The line DesktopShell.kt prints once Home is drawn (smokeTestPassed): change both.
passed="anikanso: smoke test: Home drawn in [0-9][0-9]* ms"

# A first start, as a new user's: empty data, config and cache folders.
mkdir -p "$work"
work=$(cd "$work" && pwd)
rm -rf "$work/user"
mkdir -p "$work/user/data" "$work/user/config" "$work/user/cache"
XDG_DATA_HOME="$work/user/data" XDG_CONFIG_HOME="$work/user/config" XDG_CACHE_HOME="$work/user/cache"
export XDG_DATA_HOME XDG_CONFIG_HOME XDG_CACHE_HOME

if command -v xvfb-run >/dev/null 2>&1; then
    set -- xvfb-run --auto-servernum --server-args="-screen 0 1280x800x24" "$launcher" --smoke-test
elif [ -n "${DISPLAY:-}" ]; then
    echo "desktop-smoke: xvfb-run isn't installed, so the app opens on the display $DISPLAY."
    set -- "$launcher" --smoke-test
else
    echo "desktop-smoke: no virtual display: install xvfb (apt install xvfb, dnf install xorg-x11-server-Xvfb)," \
        "or run it in a desktop session." >&2
    exit 1
fi

# A session bus of its own, so that the app never meets the user's (ADR-0071). It ends with the app.
if ! command -v dbus-run-session >/dev/null 2>&1; then
    echo "desktop-smoke: no dbus-run-session: install it (apt install dbus-daemon, dnf install dbus-daemon)." >&2
    exit 1
fi
set -- dbus-run-session -- "$@"

log="$work/desktop-smoke.log"
echo "desktop-smoke: starting $launcher --smoke-test"
status=0
timeout --kill-after=10 "$seconds" "$@" >"$log" 2>&1 || status=$?
if [ "$status" -eq 0 ] && line=$(grep -x "$passed" "$log"); then
    echo "$line"
    echo "desktop-smoke: the packaged app drew Home and exited with code 0."
    exit 0
fi

tail -n 40 "$log" >&2 || true
case "$status" in
    0) outcome="exited with code 0 without drawing Home" ;;
    124 | 137) outcome="didn't draw Home within $seconds seconds" ;;
    *) outcome="exited with code $status" ;;
esac
echo "[AF-RELEASE-06] the packaged desktop app $outcome, at $launcher (its output: $log)." \
    "Fix: read the app's output for the error; for a missing java.* or jdk.* class, add the module that" \
    "./gradlew :app:desktop:suggestRuntimeModules lists to RUNTIME_MODULES in DesktopPackaging.kt." \
    "Why: docs/adr/0049-desktop-testing.md" >&2
exit 1
