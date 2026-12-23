#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Runs the tests of the desktop's keyring (ADR-0069) on session buses of their own: with gnome-keyring open, with it
# locked, with no keyring on the bus and with no bus at all. `./gradlew ciDesktopKeyring` compiles them and runs this;
# how to run it locally: docs/CI.md.
#
#   scripts/ci/desktop-keyring.sh <work folder> <java> <class path> <test> <test, locked> <test, none>
#
# It needs dbus-run-session and gnome-keyring-daemon, which scripts/ci/install-keyring.sh installs on CI. The buses and
# the keyring are its own, so your session's keyring is never touched.
set -eu

# Inside the bus: starts the keyring, unlocked with a new password, and runs the rest of the arguments.
if [ "${1:-}" = --with-keyring ]; then
    shift
    control=$(mktemp -d)
    printf 'anikanso' | gnome-keyring-daemon --foreground --unlock --components=secrets \
        --control-directory="$control" >"$KEYRING_LOG" 2>&1 &
    daemon=$!
    trap 'kill "$daemon" 2>/dev/null || true; rm -rf "$control"' EXIT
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
cat >"$work/bus.conf" <<'EOF'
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
</busconfig>
EOF

on_a_bus() {
    dbus-run-session --config-file="$work/bus.conf" -- "$@"
}

echo "desktop-keyring: with gnome-keyring open"
on_a_bus "$script" --with-keyring "$java" -cp "$classpath" org.junit.runner.JUnitCore "$open"
echo "desktop-keyring: with gnome-keyring locked"
on_a_bus "$script" --with-keyring "$java" -cp "$classpath" org.junit.runner.JUnitCore "$locked"
echo "desktop-keyring: with a bus and no keyring"
on_a_bus "$java" -cp "$classpath" org.junit.runner.JUnitCore "$none"
echo "desktop-keyring: with no bus"
DBUS_SESSION_BUS_ADDRESS="unix:path=$work/no-bus" "$java" -cp "$classpath" org.junit.runner.JUnitCore "$none"
