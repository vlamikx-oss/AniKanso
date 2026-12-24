#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Installs what packaging the desktop app, `./gradlew ciDesktopKeyring`, `./gradlew ciDesktopSmoke` and the release's
# check of the packages need and the CI runner may lack: a D-Bus session bus, gnome-keyring, xvfb-run and cpio. It does
# nothing where all of them are there.
#
#   scripts/ci/install-keyring.sh
#
# It uses apt and sudo, as Ubuntu's runners have them.
set -eu

if command -v dbus-run-session >/dev/null 2>&1 && command -v dbus-send >/dev/null 2>&1 &&
    command -v gnome-keyring-daemon >/dev/null 2>&1 && command -v xvfb-run >/dev/null 2>&1 &&
    command -v cpio >/dev/null 2>&1; then
    echo "install-keyring: D-Bus, gnome-keyring, xvfb and cpio are already installed."
    exit 0
fi
sudo apt-get update -qq
sudo apt-get install -y -qq --no-install-recommends dbus dbus-daemon gnome-keyring xvfb xauth cpio
