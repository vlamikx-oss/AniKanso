#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Writes the release keystore from the SIGNING_KEYSTORE_BASE64 secret into a file and points SIGNING_STORE_FILE at it,
# for `./gradlew ciRelease` in the release workflow (docs/RELEASING.md, docs/CI.md).
#
#   scripts/ci/release-keystore.sh [<keystore file>]       default: $RUNNER_TEMP/release.jks
#
# In GitHub Actions SIGNING_STORE_FILE goes to GITHUB_ENV, so the later steps see it. Make the secret with
# `base64 -w0 release.jks`.
set -eu

if [ -z "${SIGNING_KEYSTORE_BASE64:-}" ]; then
    echo "release-keystore.sh: SIGNING_KEYSTORE_BASE64 isn't set. Add the keystore as that Actions secret" \
        "(base64 -w0 release.jks), next to SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS and SIGNING_KEY_PASSWORD, as" \
        "docs/CI.md describes." >&2
    exit 1
fi
store=${1:-${RUNNER_TEMP:-${TMPDIR:-/tmp}}/release.jks}
umask 077
if ! printf '%s' "$SIGNING_KEYSTORE_BASE64" | base64 -d >"$store" 2>/dev/null || [ ! -s "$store" ]; then
    rm -f "$store"
    echo "release-keystore.sh: SIGNING_KEYSTORE_BASE64 isn't base64; make it with base64 -w0 release.jks." >&2
    exit 1
fi
if [ -n "${GITHUB_ENV:-}" ]; then
    echo "SIGNING_STORE_FILE=$store" >>"$GITHUB_ENV"
fi
echo "release-keystore.sh: wrote the keystore to $store (SIGNING_STORE_FILE)."
