#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Asks AniList one tiny question before a live run, such as the Android smoke test, so an outage of AniList doesn't
# fail a change that has nothing to do with it (docs/adr/0060-minified-smoke-test.md).
#
#   scripts/ci/probe-anilist.sh        exit code 0: AniList answers, so run the live test
#                                      exit code 75: it doesn't, so skip the test and pass; a warning says why
#                                      exit code 1: it doesn't, and SKIP_ON_OUTAGE=false forbids skipping
#                                      any other: the probe itself is broken
#
# AniList isn't answering when the connection fails or times out, on a 5xx, on its "API has been temporarily disabled"
# (a 403), and on a second 429 after the first one's Retry-After was waited out. After any other answer the live test
# runs, and finds out what is wrong. LiveSchema.kt in build-logic sorts the answers for checkLiveSchema much the same.
#
# SKIP_ON_OUTAGE (default true): Gradle sets it from -Panikanso.liveChecks.skipOnOutage. ANILIST_URL and
# PROBE_TIMEOUT_SECONDS are for the script's test, ProbeAniListTest in build-logic.
set -eu

url=${ANILIST_URL:-https://graphql.anilist.co}
timeout=${PROBE_TIMEOUT_SECONDS:-30}
# AniList's window is a minute. A server that asks for a much longer wait isn't answering this run.
default_wait=60
longest_wait=300

if ! command -v curl >/dev/null 2>&1; then
    echo "probe-anilist: curl is missing; install it, or put it on the PATH." >&2
    exit 2
fi
answer=$(mktemp -d)
trap 'rm -rf "$answer"' EXIT

# Sets $status to the HTTP status, or to nothing and $reason to curl's message when there was no answer.
ask() {
    code=0
    : >"$answer/headers"
    : >"$answer/body"
    status=$(curl --silent --show-error --max-time "$timeout" --header 'Content-Type: application/json' \
        --header 'Accept: application/json' --data '{"query":"{ Media(id: 1) { id } }"}' \
        --dump-header "$answer/headers" --output "$answer/body" --write-out '%{http_code}' \
        "$url" 2>"$answer/error") || code=$?
    case "$code" in
        0) reason="HTTP $status" ;;
        1 | 2 | 3 | 4 | 23)
            # A protocol, an option, a URL or a file curl can't use: ours to fix, whatever AniList does.
            cat "$answer/error" >&2
            echo "probe-anilist: curl could not ask $url (exit code $code); its message is above." >&2
            exit 2
            ;;
        *)
            status=
            reason=$(tr -d '\r' <"$answer/error" | head -n 1)
            ;;
    esac
}

not_answering() {
    if [ "${SKIP_ON_OUTAGE:-true}" = true ]; then
        prefix=
        # GitHub shows such a line on the run's page.
        if [ "${GITHUB_ACTIONS:-}" = true ]; then prefix="::warning::"; fi
        echo "${prefix}AniList isn't answering ($reason), so the live test was skipped."
        exit 75
    fi
    echo "probe-anilist: AniList isn't answering ($reason), and skipping is off." >&2
    exit 1
}

ask
if [ "$status" = 429 ]; then
    wait=$(tr -d '\r' <"$answer/headers" | sed -n 's/^[Rr][Ee][Tt][Rr][Yy]-[Aa][Ff][Tt][Ee][Rr]: *//p' | head -n 1)
    case "$wait" in
        '' | *[!0-9]*) wait=$default_wait ;;
    esac
    if [ "${#wait}" -gt 4 ] || [ "$wait" -gt "$longest_wait" ]; then
        reason="HTTP 429, retry after $wait s"
        not_answering
    fi
    echo "probe-anilist: AniList limits the rate; asking again in $wait s."
    sleep "$wait"
    ask
    if [ "$status" = 429 ]; then
        reason="HTTP 429 twice"
        not_answering
    fi
fi
case "$status" in
    '' | 5??) not_answering ;;
    403) if grep -qi 'API.*disabled' "$answer/body"; then not_answering; fi ;;
esac
echo "probe-anilist: AniList answers ($reason)."
