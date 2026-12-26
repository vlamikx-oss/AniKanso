#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Runs the tests of the desktop's keyring (ADR-0069) on session buses of their own: with gnome-keyring open, with it
# started only by the name of KDE's wallet, with it locked, with no keyring on the bus and with no bus at all.
# `./gradlew ciDesktopKeyring` compiles them and runs this; how to run it locally: docs/CI.md.
#
#   scripts/ci/desktop-keyring.sh <work folder> <java> <class path> <test> <test, locked> <test, none>
#
# It needs dbus-run-session and gnome-keyring-daemon, which scripts/ci/install-keyring.sh installs on CI. The buses and
# the keyring are its own, so your session's keyring is never touched.
set -eu

# Inside the bus: starts the keyring, unlocked with a new password, and runs the rest of the arguments. Without any, it
# is a service that the bus starts: it leaves the keyring running, which ends with the bus.
if [ "${1:-}" = --with-keyring ]; then
    shift
    control=$(mktemp -d "$XDG_RUNTIME_DIR/control.XXXXXX")
    printf 'anikanso' | gnome-keyring-daemon --foreground --unlock --components=secrets \
        --control-directory="$control" >"$KEYRING_LOG" 2>&1 &
    daemon=$!
    [ "$#" -eq 0 ] || trap 'kill "$daemon" 2>/dev/null || true; rm -rf "$control"' EXIT
    tries=0
    until dbus-send --session --print-reply --dest=org.freedesktop.DBus /org/freedesktop/DBus \
        org.freedesktop.DBus.NameHasOwner string:org.freedesktop.secrets | grep -q 'boolean true'; do
        tries=$((tries + 1))
        if [ "$tries" -ge 50 ]; then
            cat "$KEYRING_LOG" >&2
            echo "desktop-keyring: gnome-keyring-daemon didn't take its name on the bus within 10 seconds." >&2
            exit 1
        fi
        sleep 0.2
    done
    # Nothing takes the name the bus started this for, and only a failure keeps the bus from waiting for it.
    [ "$#" -gt 0 ] || exit 1
    status=0
    "$@" || status=$?
    exit "$status"
fi

if [ "$#" -ne 6 ]; then
    echo "usage: $0 <work folder> <java> <class path> <test> <test, locked> <test, none>" >&2
    exit 2
fi
for tool in dbus-run-session dbus-send gnome-keyring-daemon; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "desktop-keyring: $tool isn't installed. Fix: apt install dbus-daemon gnome-keyring, or" \
            "dnf install dbus-daemon dbus-tools gnome-keyring." >&2
        exit 1
    fi
done
script=$(cd "$(dirname "$0")" && pwd)/$(basename "$0")
java=$2 classpath=$3 open=$4 locked=$5 none=$6

# Empty folders, so the daemon makes a new keyring and never finds yours.
rm -rf "$1"
mkdir -p "$1/data" "$1/config" "$1/cache" "$1/runtime"
chmod 700 "$1/runtime"
work=$(cd "$1" && pwd)
XDG_DATA_HOME="$work/data" XDG_CONFIG_HOME="$work/config" XDG_CACHE_HOME="$work/cache" XDG_RUNTIME_DIR="$work/runtime"
KEYRING_LOG="$work/gnome-keyring.log"
export XDG_DATA_HOME XDG_CONFIG_HOME XDG_CACHE_HOME XDG_RUNTIME_DIR KEYRING_LOG
unset GNOME_KEYRING_CONTROL DISPLAY WAYLAND_DISPLAY || true

# A bus that starts no service by itself, so what is on it is only what this script puts there.
bus_config() {
    cat <<EOF
<!DOCTYPE busconfig PUBLIC "-//freedesktop//DTD D-Bus Bus Configuration 1.0//EN"
 "http://www.freedesktop.org/standards/dbus/1.0/busconfig.dtd">
<busconfig>
  <type>session</type>
  <listen>unix:tmpdir=/tmp</listen>
  <auth>EXTERNAL</auth>
  <policy context="default">
    <allow send_destination="*" eavesdrop="true"/>
    <allow eavesdrop="true"/>
    <allow own="*"/>
  </policy>
  $1
</busconfig>
EOF
}
bus_config "" >"$work/bus.conf"

# KDE's wallet answers as the Secret Service once it runs, but the bus can start it only by a name of KDE's own. Here
# that name starts gnome-keyring.
mkdir -p "$work/services"
printf '[D-BUS Service]\nName=org.kde.secretservicecompat\nExec=%s --with-keyring\n' "$script" \
    >"$work/services/org.kde.secretservicecompat.service"
bus_config "<servicedir>$work/services</servicedir>" >"$work/kde-bus.conf"

# How a test JVM starts: a crash writes its report next to the logs, and one that stands still is killed after five
# minutes. The tests take seconds.
set -- timeout --kill-after=15 300 "$java" "-XX:ErrorFile=$work/hs_err_%p.log" -XX:-CreateCoredumpOnCrash \
    -cp "$classpath" org.junit.runner.JUnitCore

# on_a_bus <its configuration> <command…>
on_a_bus() {
    config=$1
    shift
    dbus-run-session --config-file="$work/$config" -- "$@"
}

echo "desktop-keyring: with gnome-keyring open"
on_a_bus bus.conf "$script" --with-keyring "$@" "$open"
echo "desktop-keyring: with a keyring that only KDE's name starts"
on_a_bus kde-bus.conf "$@" "$open"
echo "desktop-keyring: with gnome-keyring locked"
on_a_bus bus.conf "$script" --with-keyring "$@" "$locked"
echo "desktop-keyring: with a bus and no keyring"
on_a_bus bus.conf "$@" "$none"
echo "desktop-keyring: with no bus"
DBUS_SESSION_BUS_ADDRESS="unix:path=$work/no-bus" "$@" "$none"
