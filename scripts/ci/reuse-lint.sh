#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Checks that every file of the repository states its license and copyright, as REUSE 3.3 asks (ADR-0061):
#
#   scripts/ci/reuse-lint.sh
#
# It runs `reuse lint` on the repository this script is in: the reuse tool when it is on the PATH (`pipx install
# reuse`), otherwise the fsfe/reuse image of the version below, through Docker or Podman. Renovate bumps the version
# (renovate.json5, customManagers). Without any of them it fails, unless REUSE_LINT_OPTIONAL=1 outside CI (CI unset),
# which only warns. In a git worktree, use the reuse tool: the image sees only the worktree, not the repository's .git
# folder, so it can't tell which files git ignores.
set -eu

# renovate: datasource=docker depName=fsfe/reuse
reuse_version=6.3.0

cd "$(dirname "$0")/../.."

lint() {
    if command -v reuse >/dev/null; then
        reuse lint
        return
    fi
    # reuse asks git which files are ignored. Docker runs as the files' owner, or git refuses the folder as someone
    # else's; rootless Podman maps its root to the caller already.
    if command -v docker >/dev/null; then
        docker run --rm --user "$(id -u):$(id -g)" -v "$PWD":/data "docker.io/fsfe/reuse:$reuse_version" lint
        return
    fi
    if command -v podman >/dev/null; then
        podman run --rm -v "$PWD":/data "docker.io/fsfe/reuse:$reuse_version" lint
        return
    fi
    # CI must lint; only a laptop without the tools may skip.
    if [ "${REUSE_LINT_OPTIONAL:-0}" = 1 ] && [ -z "${CI:-}" ]; then
        echo "reuse lint skipped: neither reuse, Docker nor Podman is installed."
        return 0
    else
        echo "reuse lint needs the reuse tool (pipx install reuse), Docker or Podman." >&2
        return 2
    fi
}

if ! lint; then
    cat >&2 <<'EOF'

reuse lint failed. Fix: give a file you wrote the SPDX header of its kind, as CONTRIBUTING.md shows (Kotlin and Gradle
scripts get it from ./gradlew spotlessApply); cover a generated file, a translation or a binary in REUSE.toml instead.
Why: docs/adr/0061-reuse-headers-and-globs.md
EOF
    exit 1
fi
