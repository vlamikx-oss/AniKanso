#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Installs the Android CLI skills this project recommends into .agents/skills, where the project's own skills are too
# (ADR-0039).
#
#   scripts/install-skills.sh
#
# Run it again to update them. The installed skills aren't committed: .gitignore lists them.
set -eu

cd "$(dirname "$0")/.."

command -v android >/dev/null 2>&1 || {
    echo "install-skills.sh: the android CLI isn't on the PATH. Fix: install it with Google's script for your" \
        "platform, such as https://dl.google.com/android/cli/latest/linux_x86_64/install.sh, then run this" \
        "script again." >&2
    exit 1
}

# Keep this list and the one in .gitignore the same.
for skill in adaptive navigation-3 navigation-event edge-to-edge testing-setup r8-analyzer \
    jetpack-compose-performance android-intent-security android-permissions-security; do
    android skills add "$skill" --project=.
done
