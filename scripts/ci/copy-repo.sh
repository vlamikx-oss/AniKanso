#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Copies the repository into a new folder for a generator's self-test, so the working tree isn't touched: the tracked
# and new files, as a commit of the working tree would hold them, plus local.properties. The copy is its own git
# repository with one commit, by <identity> <identity@localhost>, so that `git status` shows what a run changed.
#
#   work=$(scripts/ci/copy-repo.sh <identity>)
#
# Prints the folder. The caller deletes it.
set -eu

identity=${1:?Usage: scripts/ci/copy-repo.sh <identity>}
repo=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/$identity.XXXXXX")

(cd "$repo" && git ls-files -z --cached --others --exclude-standard) |
    (cd "$repo" && tar -cf - --null -T -) | tar -xf - -C "$work"
[ ! -f "$repo/local.properties" ] || cp "$repo/local.properties" "$work/"

cd "$work"
git init -q
git config user.name "$identity"
git config user.email "$identity@localhost"
git config commit.gpgsign false
git add -A
git commit -q -m snapshot
echo "$work"
