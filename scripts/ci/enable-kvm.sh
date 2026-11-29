#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Lets the runner's user open /dev/kvm, so the Android emulator runs with hardware acceleration on GitHub's Linux
# runners, for `./gradlew ciSmoke`. Needs sudo; on your own machine, join the kvm group instead.
#
#   scripts/ci/enable-kvm.sh
set -eu

if [ ! -e /dev/kvm ]; then
    echo "enable-kvm.sh: this machine has no /dev/kvm, so the emulator would run without acceleration." >&2
    exit 1
fi
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' |
    sudo tee /etc/udev/rules.d/99-kvm4all.rules >/dev/null
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
echo "enable-kvm.sh: /dev/kvm is open to every user."
