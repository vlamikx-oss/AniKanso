#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# The desktop smoke test: starts the packaged app, with its bundled Java runtime, on a virtual display:
#
# - five times with `--smoke-test`: the app must take its name on the session bus, draw Home, print how long that took
#   and exit with code 0. It asks nobody for anything. This catches what only the package shows, such as a Java module
#   missing from the runtime. The median time goes to the job summary, and with FAIL_OVER_BUDGET=true, one over the
#   budget is [AF-RELEASE-10].
# - then once with `--smoke-test=live`: it must load Discover's first Chart from AniList too, through the same runtime.
#
# Every start requires the package's AOT cache, so one that the JVM refuses fails too, instead of only starting slower.
# A failed start is [AF-RELEASE-06]. `./gradlew ciDesktopSmoke` builds the app folder and runs this; why:
# docs/adr/0049-desktop-testing.md and docs/adr/0077-performance-budget.md.
#
#   scripts/ci/desktop-smoke.sh [--once] <app folder, with bin/<start script>> <work folder>
#
# --once starts the app a single time with `--smoke-test` and does nothing else, as desktop-packages.sh needs it.
#
# The display is xvfb-run's (apt install xvfb); without it, the display DISPLAY names. The app keeps its files in the
# work folder, never in the user's own. The starts share one D-Bus session, made for them by dbus-run-session
# (apt install dbus-daemon), so each finds the name that the one before it gave back (ADR-0071). SMOKE_TIMEOUT
# (default 120) is how many seconds each start gets.
#
# scripts/ci/probe-anilist.sh is asked before the live start: while AniList isn't answering, that one is skipped with a
# warning, or fails when SKIP_ON_OUTAGE is false. OFFLINE_SAMPLE=true says the app never asks AniList, so nor does this,
# and that it takes no name.
set -eu

# How long Home may take to draw in a release: the median of the starts, in milliseconds (ADR-0077).
budget=1500
starts=5

once=false
if [ "${1:-}" = --once ]; then
    once=true
    shift
fi
if [ "$#" -ne 2 ] || [ ! -d "$1" ]; then
    echo "usage: $0 [--once] <app folder, with bin/<start script>> <work folder>" >&2
    exit 2
fi

# A session bus of its own, so that the app never meets the user's (ADR-0071). It ends with this script.
if [ "${SMOKE_ON_OWN_BUS:-}" != true ]; then
    if ! command -v dbus-run-session >/dev/null 2>&1; then
        echo "desktop-smoke: no dbus-run-session: install it (apt install dbus-daemon, dnf install dbus-daemon)." >&2
        exit 1
    fi
    [ "$once" = false ] || set -- --once "$@"
    SMOKE_ON_OWN_BUS=true exec dbus-run-session -- "$0" "$@"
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
# The lines the app prints (SmokeTest.kt): change both.
name_taken="anikanso: smoke test: took dev.vlamikx.anikanso on the session bus"
home_drawn="anikanso: smoke test: Home drawn in [0-9][0-9]* ms"
chart_loaded="anikanso: smoke test: the first Chart loaded with [0-9][0-9]* titles"

mkdir -p "$work"
work=$(cd "$work" && pwd)

if command -v xvfb-run >/dev/null 2>&1; then
    display=xvfb
elif [ -n "${DISPLAY:-}" ]; then
    echo "desktop-smoke: xvfb-run isn't installed, so the app opens on the display $DISPLAY."
    display=own
else
    echo "desktop-smoke: no virtual display: install xvfb (apt install xvfb, dnf install xorg-x11-server-Xvfb)," \
        "or run it in a desktop session." >&2
    exit 1
fi

fail() {
    echo "[AF-RELEASE-06] $1 Why: docs/adr/0049-desktop-testing.md" >&2
    exit 1
}

# launch <argument> <the line that says it passed> <what the app does, for a failure> <log name>
launch() {
    # A first start, as a new user's: empty data, config and cache folders.
    rm -rf "$work/user"
    mkdir -p "$work/user/data" "$work/user/config" "$work/user/cache"
    XDG_DATA_HOME="$work/user/data" XDG_CONFIG_HOME="$work/user/config" XDG_CACHE_HOME="$work/user/cache"
    export XDG_DATA_HOME XDG_CONFIG_HOME XDG_CACHE_HOME

    log="$work/$4"
    # The start script passes its arguments to the app, so the JVM takes its option from here. With it, a cache that the
    # JVM refuses, or that isn't there, ends the start.
    JAVA_TOOL_OPTIONS="-XX:AOTMode=on"
    export JAVA_TOOL_OPTIONS
    echo "desktop-smoke: starting $launcher $1"
    status=0
    if [ "$display" = xvfb ]; then
        timeout --kill-after=10 "$seconds" \
            xvfb-run --auto-servernum --server-args="-screen 0 1280x800x24" "$launcher" "$1" >"$log" 2>&1 || status=$?
    else
        timeout --kill-after=10 "$seconds" "$launcher" "$1" >"$log" 2>&1 || status=$?
    fi
    missing=$3
    if [ "${OFFLINE_SAMPLE:-false}" != true ] && ! grep -qxF "$name_taken" "$log"; then
        missing="take its name on the session bus"
    elif [ "$status" -eq 0 ] && line=$(grep -x "$2" "$log"); then
        echo "$line"
        return
    fi

    tail -n 40 "$log" >&2 || true
    case "$status" in
        0) outcome="exited with code 0, but it didn't $missing" ;;
        124 | 137) outcome="didn't $missing within $seconds seconds" ;;
        *) outcome="exited with code $status" ;;
    esac
    fail "the packaged desktop app $outcome, at $launcher $1 (its output: $log). Fix: read the app's output for the \
error; for a missing java.* or jdk.* class, add the module that ./gradlew :app:desktop:suggestRuntimeModules lists to \
RUNTIME_MODULES in DesktopPackaging.kt; for an AOT cache that can't be used, build the package again and find what \
changed its files or their timestamps after the cache was made."
}

if [ "$once" = true ]; then
    launch --smoke-test "$home_drawn" "draw Home" desktop-smoke.log
    exit 0
fi

rm -f "$work"/desktop-smoke-*.log
times=
start=1
while [ "$start" -le "$starts" ]; do
    log_name="desktop-smoke-$start.log"
    launch --smoke-test "$home_drawn" "draw Home" "$log_name"
    times="$times $(sed -n 's/^anikanso: smoke test: Home drawn in \([0-9]*\) ms$/\1/p' "$work/$log_name")"
    start=$((start + 1))
done
# Unquoted, so that each time is a line.
# shellcheck disable=SC2086
median=$(printf '%s\n' $times | sort -n | sed -n "$((starts / 2 + 1))p")
report="Home drawn in a median of $median ms over $starts starts (${times# } ms); a release may take $budget ms"
echo "desktop-smoke: $report."
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    printf 'Desktop: %s.\n' "$report" >>"$GITHUB_STEP_SUMMARY"
fi
if [ "${FAIL_OVER_BUDGET:-false}" = true ] && [ "$median" -gt "$budget" ]; then
    echo "[AF-RELEASE-10] the packaged desktop app draws Home in a median of $median ms, over $budget ms, at $launcher. \
Fix: compare the job summaries of earlier runs to find the change that made the start slower, and make it faster; when \
only this run is slow, run it again. Why: docs/adr/0077-performance-budget.md" >&2
    exit 1
fi

if [ "${OFFLINE_SAMPLE:-false}" != true ]; then
    probe=0
    "$(dirname "$0")/probe-anilist.sh" || probe=$?
    case "$probe" in
        0) ;;
        75) exit 0 ;;
        1)
            fail "AniList isn't answering, so the packaged desktop app can't be tested against it, at $launcher \
--smoke-test=live. Fix: wait until AniList answers, then run it again."
            ;;
        *) exit "$probe" ;;
    esac
fi
launch --smoke-test=live "$chart_loaded" "load Discover's first Chart" desktop-smoke-live.log
echo "desktop-smoke: the packaged app drew Home, loaded a Chart and exited with code 0."
