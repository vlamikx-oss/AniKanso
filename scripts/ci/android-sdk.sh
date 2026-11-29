# Sourced by the scripts in scripts/ci, never run: finds the Android SDK's tools when they aren't on the PATH.
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
#
#   . "$root/scripts/ci/android-sdk.sh"

# The SDK folder, from ANDROID_HOME or ANDROID_SDK_ROOT; empty when neither is set.
android_sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}

# Puts the newest build tools that hold apksigner first on the PATH, unless apksigner is on it already. Returns 1 when
# there are none.
put_apksigner_on_path() {
    command -v apksigner >/dev/null 2>&1 && return 0
    build_tools=
    # The build tools' folders are named by version; the glob lists them oldest first.
    for build_tools_dir in "$android_sdk"/build-tools/*/; do
        if [ -x "${build_tools_dir}apksigner" ]; then build_tools=${build_tools_dir%/}; fi
    done
    [ -n "$build_tools" ] || return 1
    PATH="$build_tools:$PATH"
    export PATH
}

# Puts the SDK's platform tools first on the PATH, unless adb is on it already. Returns 1 when they aren't there.
put_adb_on_path() {
    command -v adb >/dev/null 2>&1 && return 0
    [ -x "$android_sdk/platform-tools/adb" ] || return 1
    PATH="$android_sdk/platform-tools:$PATH"
    export PATH
}
