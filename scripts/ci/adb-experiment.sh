#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Temporary, for .github/workflows/adb-experiment.yml.
set -u
. scripts/ci/android-sdk.sh
put_adb_on_path; put_apksigner_on_path
export MAESTRO_CLI_NO_ANALYTICS=1
mkdir -p out
app=dev.vlamikx.anikanso
apk=$(find apk -name '*.apk' | head -n 1)
keytool -genkeypair -storetype PKCS12 -keystore k.p12 -storepass smoketest -alias smoke -keyalg RSA -keysize 2048 \
    -validity 3650 -dname "CN=x" >/dev/null 2>&1
apksigner sign --ks k.p12 --ks-pass pass:smoketest --out out.apk "$apk" 2>/dev/null
{ adb version; adb host-features; adb features; nproc; free -m; } >out/versions.txt 2>&1
adb install -r out.apk
printf 'appId: %s\n---\n- launchApp:\n    clearState: true\n' "$app" >flow.yaml
adb logcat -v threadtime -s adbd >out/adbd.txt 2>&1 &
end=$(($(date +%s) + 540)); i=0
while [ "$(date +%s)" -lt "$end" ]; do
    i=$((i + 1)); start=$(date +%T.%N)
    if maestro test --test-output-dir "out/m$i" flow.yaml >"out/m$i.txt" 2>&1; then r=ok; rm -rf "out/m$i" "out/m$i.txt"; else r=FAILED; fi
    echo "EXP maestro $i $start $r load=$(cut -d' ' -f1 /proc/loadavg)" | tee -a out/result.txt
    j=0
    while [ $j -lt 10 ]; do
        j=$((j + 1)); at=$(date +%T.%N)
        o=$(adb shell pm clear "$app" 2>&1); s=$(adb get-state 2>&1)
        [ "$o $s" = "Success device" ] || echo "EXP clear $i.$j $at '$o' '$s'" | tee -a out/result.txt
    done
done
cp /tmp/adb.*.log out/ 2>/dev/null
adb logcat -d -b crash >out/crash.txt 2>&1
exit 0
