#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# The Android smoke test: installs the minified release APK on the connected device or emulator and runs the Maestro
# flow .maestro/smoke.yaml on it, failing with [AF-RELEASE-05]. `./gradlew ciSmoke` builds the APK and runs it; why it
# works this way: docs/adr/0060-minified-smoke-test.md. How to run it: docs/RELEASING.md.
#
#   scripts/ci/android-smoke.sh <release APK folder, with output-metadata.json> <R8 mapping file> <work folder>
#
# ANDROID_SERIAL picks one of several devices; SMOKE_ATTEMPTS (default 2) is how often a failed flow is run.
# Before each attempt it waits until the device is online and booted, up to DEVICE_TIMEOUT_SECONDS (default 180). An
# attempt that lost the connection to the device says nothing about the app, so it is repeated and doesn't count.
# After DEVICE_LOSSES of them (default 5) the test fails, with a message that blames the device.
# scripts/ci/probe-anilist.sh is asked first: while AniList isn't answering, the test passes with a warning and runs
# nothing, or fails when SKIP_ON_OUTAGE is false. OFFLINE_SAMPLE=true says the APK never asks AniList, so nor does this.
set -eu

if [ "$#" -ne 3 ] || [ ! -d "$1" ]; then
    echo "usage: $0 <release APK folder, with output-metadata.json> <R8 mapping file> <work folder>" >&2
    exit 2
fi
root=$(cd "$(dirname "$0")/../.." && pwd)
flow="$root/.maestro/smoke.yaml"
mapping=$2
work=$3
mkdir -p "$work"
app_id=$(sed -n 's/^appId: *//p' "$flow")

attempts=${SMOKE_ATTEMPTS:-2}
device_timeout=${DEVICE_TIMEOUT_SECONDS:-180}
device_losses=${DEVICE_LOSSES:-5}
check_number() {
    case "$2" in
        '' | *[!0-9]* | 0*)
            echo "android-smoke: $1 is '$2'; set it to a positive whole number, such as $3." >&2
            exit 2
            ;;
    esac
}
check_number SMOKE_ATTEMPTS "$attempts" 2
check_number DEVICE_TIMEOUT_SECONDS "$device_timeout" 180
check_number DEVICE_LOSSES "$device_losses" 5

# The APK the variant built, as AGP lists it, never an older file that happens to lie in the folder.
metadata="$1/output-metadata.json"
if [ ! -f "$metadata" ]; then
    echo "android-smoke: $metadata is missing; build the APK with ./gradlew :app:android:assembleRelease." >&2
    exit 2
fi
outputs=$(sed -n 's/.*"outputFile": *"\([^"]*\)".*/\1/p' "$metadata")
if [ -z "$outputs" ] || [ "$(printf '%s\n' "$outputs" | wc -l)" -ne 1 ]; then
    echo "android-smoke: $metadata lists $(printf '%s' "$outputs" | grep -c . || true) APKs; the smoke test" \
        "installs exactly one, the universal APK." >&2
    exit 2
fi
apk="$1/$outputs"
[ -f "$apk" ] || { echo "android-smoke: $apk, which $metadata lists, is missing." >&2; exit 2; }

. "$root/scripts/ci/android-sdk.sh"
put_adb_on_path || true
put_apksigner_on_path || true
if ! command -v maestro >/dev/null 2>&1 && [ -x "$HOME/.maestro/bin/maestro" ]; then
    PATH="$HOME/.maestro/bin:$PATH"
    export PATH
fi
for tool in adb apksigner keytool maestro; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "android-smoke: $tool is missing. Set ANDROID_HOME, install a JDK or Maestro, or put it on the PATH." >&2
        exit 1
    fi
done

if [ "${OFFLINE_SAMPLE:-false}" != true ]; then
    probe=0
    "$root/scripts/ci/probe-anilist.sh" || probe=$?
    case "$probe" in
        0) ;;
        75) exit 0 ;;
        1)
            echo "[AF-RELEASE-05] AniList isn't answering, so the minified release app can't be tested against it, at" \
                ".maestro/smoke.yaml. Fix: wait until AniList answers, then run it again." \
                "Why: docs/adr/0060-minified-smoke-test.md" >&2
            exit 1
            ;;
        *) exit "$probe" ;;
    esac
fi

# Every adb call has a time limit: a device that hangs instead of answering would keep adb waiting for ever.
adb() {
    case "${1:-}" in
        install | uninstall | pull) limit=300 ;;
        *) limit=30 ;;
    esac
    if command -v timeout >/dev/null 2>&1; then timeout "$limit" adb "$@"; else command adb "$@"; fi
}

device_state() { adb get-state 2>&1 | tr -d '\r' | tail -n 1; }

device_ready() {
    [ "$(device_state)" = device ] &&
        [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]
}

# Waits until the device is online and booted, and has adb connect to an offline one again. Exits when it stays away.
wait_for_device() {
    if device_ready; then return 0; fi
    state=$(device_state)
    case "$state" in
        *"more than one device"*)
            echo "android-smoke: $state; pick one with ANDROID_SERIAL." >&2
            exit 1
            ;;
    esac
    echo "android-smoke: the device isn't ready ($state); waiting up to $device_timeout s for it." >&2
    deadline=$(($(date +%s) + device_timeout))
    while [ "$(date +%s)" -lt "$deadline" ]; do
        adb reconnect offline >/dev/null 2>&1 || true
        sleep 2
        if device_ready; then
            echo "android-smoke: the device is back." >&2
            return 0
        fi
    done
    fail_for_device "wasn't online and booted within $device_timeout s ($(device_state))"
}

# adb's own log is the only place that says why a connection went.
keep_adb_log() { cp "${TMPDIR:-/tmp}/adb.$(id -u).log" "$work/adb.log" 2>/dev/null || true; }

# Whether the app has failed an attempt.
app_failed=

fail_for_device() {
    keep_adb_log
    blame="the emulator or device failed the smoke test, not the app: it"
    [ -z "$app_failed" ] || blame="the app failed the flow (see $work/maestro), and then the emulator or device: it"
    echo "[AF-RELEASE-05] $blame $1, at .maestro/smoke.yaml" \
        "(adb's log, if it wrote one, in $work/adb.log). Fix: run it again; in GitHub Actions, choose" \
        "\"Re-run failed jobs\". Why: docs/adr/0060-minified-smoke-test.md" >&2
    exit 1
}

# An unsigned APK, from a build without the SIGNING_* variables, is signed in a copy with a throwaway key.
key_name="CN=AniKanso smoke test"
if ! apksigner verify "$apk" >/dev/null 2>&1; then
    key="$work/smoke-key.p12"
    if [ ! -f "$key" ]; then
        keytool -genkeypair -storetype PKCS12 -keystore "$key" -storepass smoketest -alias smoke -keyalg RSA \
            -keysize 2048 -validity 3650 -dname "$key_name" >/dev/null
    fi
    signed="$work/$(basename "$apk" .apk)-smoke.apk"
    apksigner sign --ks "$key" --ks-pass pass:smoketest --out "$signed" "$apk"
    echo "android-smoke: signed a copy of the unsigned APK with the throwaway key in $key"
    apk=$signed
fi

# Whether the copy of the app on the device was signed by a smoke test's throwaway key, this one or an earlier one.
installed_by_smoke() {
    installed=$(adb shell pm path "$app_id" 2>/dev/null | sed -n 's/^package://p' | head -n 1 | tr -d '\r')
    [ -n "$installed" ] || return 1
    adb pull "$installed" "$work/installed.apk" >/dev/null 2>&1 || return 1
    apksigner verify --print-certs "$work/installed.apk" 2>/dev/null | grep -qF "$key_name"
}

wait_for_device
echo "android-smoke: installing $apk"
if ! output=$(adb install -r "$apk" 2>&1); then
    case "$output" in
        *INSTALL_FAILED_UPDATE_INCOMPATIBLE*)
            if installed_by_smoke; then
                # A key from an earlier smoke test, before a clean. The flow clears the app's data anyway.
                echo "android-smoke: $app_id is installed with an earlier smoke test's key, which a clean replaced;" \
                    "reinstalling it."
                if ! adb uninstall "$app_id" >/dev/null || ! adb install "$apk"; then
                    echo "android-smoke: adb could not reinstall $apk; its message is above." >&2
                    exit 1
                fi
            else
                printf '%s\n' "$output" >&2
                echo "android-smoke: $app_id is installed with another key than the smoke test's, such as a" \
                    "release from elsewhere. Removing it deletes its data; if that is fine: adb uninstall $app_id" >&2
                exit 1
            fi
            ;;
        *)
            printf '%s\n' "$output" >&2
            [ "$(device_state)" = device ] || fail_for_device "went offline during the install"
            echo "android-smoke: adb could not install $apk; its message is above." >&2
            exit 1
            ;;
    esac
fi
rm -f "$work/installed.apk"

# A cold CI emulator often shows "Pixel Launcher isn't responding" over the app, and Maestro then can't see it. The
# flow is no place for system dialogs, so they are off for the run: a crash of the app still fails the flow and lands
# in the crash log. The device's own setting comes back at the end.
hide_dialogs=$(adb shell settings get global hide_error_dialogs 2>/dev/null | tr -d '\r')
restore_dialogs() {
    case "$hide_dialogs" in
        0 | 1) adb shell settings put global hide_error_dialogs "$hide_dialogs" >/dev/null 2>&1 || true ;;
        *) adb shell settings delete global hide_error_dialogs >/dev/null 2>&1 || true ;;
    esac
}
trap restore_dialogs EXIT
# Before each attempt, since the device may have gone away while an earlier one was prepared.
prepare_device() {
    adb logcat -b crash -c >/dev/null 2>&1 || true
    adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
    # The setting stops new dialogs only. One from the boot stays open, over every attempt, until its app is stopped.
    adb shell dumpsys window 2>/dev/null | tr -d '\r' |
        sed -n 's/.*Application Not Responding: \([A-Za-z0-9_.]*\).*/\1/p' | sort -u |
        while read -r frozen; do
            echo "android-smoke: $frozen isn't responding; stopping it to close the system's dialog about it."
            adb shell am force-stop "$frozen" </dev/null >/dev/null 2>&1 || true
        done
}
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true
device=
[ -n "${ANDROID_SERIAL:-}" ] && device="--device=$ANDROID_SERIAL"

# Whether losing the device is what failed the attempt with its files in $1. Only the first error counts: adb can also
# go away after the app has failed. Any doubt makes it the app's failure.
failed_by_device() {
    log=$(find "$1" -name maestro.log -exec cat {} + 2>/dev/null) || true
    gone="\(host:transport[^)]*\): device (offline|'[^']*' not found)"
    error=$(printf '%s\n' "$log" | grep '\[ERROR\]' | head -n 1)
    case "$error" in
        # An adb command of Maestro's failed, or it names no reason; that the device was gone may follow in the trace.
        *"CommandFailed: Command failed ("* | *"CommandFailed: null"*) printf '%s\n' "$log" | grep -qE "$gone" ;;
        # It never came to a step that failed.
        '') ! printf '%s\n' "$log" | grep -q FAILED && [ "$(device_state)" != device ] ;;
        *) return 1 ;;
    esac
}

# Adds the attempt's crashes to crash.log. Returns 0 when the app is among them, or when the device won't say.
app_crashed() {
    if ! crashes=$(adb logcat -b crash -d 2>&1); then
        wait_for_device
        crashes=$(adb logcat -b crash -d 2>&1) || return 0
    fi
    printf '%s\n' "$crashes" >>"$work/crash.log"
    case "$crashes" in *"$app_id"*) return 0 ;; *) return 1 ;; esac
}

: >"$work/crash.log"
attempt=1
losses=0
while :; do
    wait_for_device
    prepare_device
    files="$work/maestro/attempt-$attempt"
    rm -rf "$files"
    # shellcheck disable=SC2086 # $device is empty or one argument.
    if maestro $device test --format junit --output "$work/report.xml" --test-output-dir "$files" "$flow"; then
        echo "android-smoke: the minified app passed the smoke flow (attempt $attempt of $attempts)."
        exit 0
    fi
    lost=
    if failed_by_device "$files"; then lost=true; else app_failed=true; fi
    if ! app_crashed && [ -n "$lost" ]; then
        losses=$((losses + 1))
        keep_adb_log
        rm -rf "$files-lost-$losses"
        [ ! -d "$files" ] || mv "$files" "$files-lost-$losses"
        [ "$losses" -lt "$device_losses" ] || fail_for_device "lost its connection to adb in $losses attempts"
        echo "android-smoke: adb lost the device during the flow, which says nothing about the app; repeating" \
            "attempt $attempt of $attempts." >&2
        continue
    fi
    app_failed=true
    [ "$attempt" -lt "$attempts" ] || break
    attempt=$((attempt + 1))
    echo "android-smoke: the flow failed; trying again (attempt $attempt of $attempts)." >&2
done
echo "[AF-RELEASE-05] the minified release app failed the smoke flow (attempts: $attempts), at .maestro/smoke.yaml" \
    "(screenshots and Maestro's log in $work/maestro, the device's crash log in $work/crash.log)." \
    "Fix: retrace the crash with the R8 mapping $mapping and add the keep rule that is missing, best by updating" \
    "the library that should ship it; if the screenshots show the API failing instead, run it again." \
    "Why: docs/adr/0060-minified-smoke-test.md" >&2
exit 1
