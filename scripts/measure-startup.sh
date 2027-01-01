#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Times the release app's cold start on a phone: ten starts, each until Android logs that Home is fully drawn. It prints
# each time and the median, and fails when the median is over 500 ms (ADR-0077). docs/RELEASING.md says how to prepare
# the phone.
#
#   scripts/measure-startup.sh
#
# It needs only adb, and runs in Git Bash on Windows too. With several devices, ANDROID_SERIAL picks one. The app is
# stopped and started, and nothing of it is changed.
set -eu

app=dev.vlamikx.anikanso
activity=$app/.MainActivity
starts=10
budget=500
# How long Home may take to be drawn after the first frame.
seconds=20

fail() {
    echo "measure-startup: $1" >&2
    exit 1
}

command -v adb >/dev/null 2>&1 || fail "adb isn't on the PATH. Fix: install Android's platform-tools."
adb get-state >/dev/null ||
    fail "adb has no device to measure. Fix: connect one, or set ANDROID_SERIAL to one of several."
[ -n "$(adb shell pm path "$app" 2>/dev/null)" ] ||
    fail "$app isn't installed. Fix: install the release candidate and log in."

# drawn_since <time>: what Android logged since then for the app, such as "1s23ms", or nothing.
drawn_since() {
    adb logcat -d -b system -s ActivityTaskManager:I -T "$1" | tr -d '\r' |
        sed -n "s|.*Fully drawn $activity: +\([0-9a-z]*\).*|\1|p" | tail -n 1
}

# milliseconds <duration>: 1023 for "1s23ms".
milliseconds() {
    left=$1
    total=0
    case "$left" in *m[0-9]*s*) total=$((${left%%m*} * 60000)) left=${left#*m} ;; esac
    case "$left" in *[0-9]s*) total=$((total + ${left%%s*} * 1000)) left=${left#*s} ;; esac
    echo $((total + ${left%ms}))
}

times=
start=1
while [ "$start" -le "$starts" ]; do
    adb shell am force-stop "$app"
    # The phone's own clock, which its log has. Only what is logged from now on belongs to this start.
    since=$(adb shell date +%s.%N | tr -d '\r' | sed 's/\(\.[0-9][0-9][0-9]\).*/\1/')
    started=$(adb shell am start -W -n "$activity" 2>&1) || fail "the app didn't start: $started"
    case "$started" in *Error*) fail "the app didn't start: $started" ;; esac
    waited=0
    drawn=$(drawn_since "$since")
    while [ -z "$drawn" ]; do
        [ "$waited" -lt "$seconds" ] || fail "start $start never logged \"Fully drawn\" within $seconds seconds. \
Fix: unlock the phone and keep its screen on."
        sleep 1
        waited=$((waited + 1))
        drawn=$(drawn_since "$since")
    done
    time=$(milliseconds "$drawn")
    echo "Start $start: $time ms"
    times="$times $time"
    start=$((start + 1))
done

# The mean of the middle two, doubled to stay a whole number.
# Unquoted, so that each time is a line.
# shellcheck disable=SC2086
middle=$(printf '%s\n' $times | sort -n | sed -n "$((starts / 2))p;$((starts / 2 + 1))p" | tr '\n' ' ')
doubled=$((${middle% * } + ${middle#* }))
median=$((doubled / 2))
[ $((doubled % 2)) -eq 0 ] || median=$median.5
echo "Home drawn in a median of $median ms over $starts cold starts; the budget is $budget ms."
[ "$doubled" -le $((budget * 2)) ] || fail "the median is over the budget, so this release can't ship. Fix: find the \
change that made the start slower, or generate the baseline profiles again (docs/RELEASING.md)."
