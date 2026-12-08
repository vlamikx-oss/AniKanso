#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Validates renovate.json5 with Renovate's own validator, in strict mode, so a broken config fails the pull request
# instead of silently stopping the dependency updates (ADR-0029).
#
#   scripts/ci/check-renovate.sh
#
# It runs Renovate's container image of the version below through Docker or Podman, so the Node.js that Renovate
# needs comes with it and nothing is installed from npm. Renovate bumps the version (renovate.json5, customManagers).
set -eu

# renovate: datasource=docker depName=ghcr.io/renovatebot/renovate
renovate_version=45.20.1

cd "$(dirname "$0")/../.."
image="ghcr.io/renovatebot/renovate:$renovate_version"
# The config is mounted read-only; the validator only reads it.
set -- run --rm -v "$PWD/renovate.json5":/usr/src/app/renovate.json5:ro -w /usr/src/app \
    --entrypoint renovate-config-validator "$image" --strict renovate.json5

if command -v docker >/dev/null; then
    exec docker "$@"
fi
if command -v podman >/dev/null; then
    exec podman "$@"
fi
echo "check-renovate.sh needs Docker or Podman, to run $image. Fix: install either, then run it again." >&2
exit 2
