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
if true; then
    # The real script, on the flow's first two steps: they send AniList nothing.
    sed -i '/^- takeScreenshot: home/q' .maestro/smoke.yaml
    mkdir -p a; cp "$apk" a/app.apk
    echo '{ "elements": [ { "outputFile": "app.apk" } ] }' >a/output-metadata.json
    [ "$VARIANT" != failure ] || sed -i "s/home-guest-card/no-such-tag/; s/90000/5000/" .maestro/smoke.yaml
    (
        until grep -rqs 'Launch app.*RUNNING' out/maestro/attempt-1; do sleep 0.1; done
        echo "EXP $VARIANT now"
        case "$VARIANT" in drop) adb reconnect ;; death) adb emu kill ;; esac
    ) &
    OFFLINE_SAMPLE=true DEVICE_TIMEOUT_SECONDS=30 scripts/ci/android-smoke.sh a mapping.txt out
    echo "EXP $VARIANT exit $?"
    find out | sort
    exit 0
fi
keytool -genkeypair -storetype PKCS12 -keystore k.p12 -storepass smoketest -alias smoke -keyalg RSA -keysize 2048 \
    -validity 3650 -dname "CN=x" >/dev/null 2>&1
apksigner sign --ks k.p12 --ks-pass pass:smoketest --out out.apk "$apk" 2>/dev/null
adb install -r out.apk
clear=true; [ "$VARIANT" = inflow ] || clear=false
printf 'appId: %s\n---\n- launchApp:\n    clearState: %s\n' "$app" "$clear" >flow.yaml
end=$(($(date +%s) + 540)); i=0
while [ "$(date +%s)" -lt "$end" ]; do
    i=$((i + 1))
    if [ "$VARIANT" = before ]; then adb shell pm clear "$app" >/dev/null || echo "EXP clear $i failed" >>out/result.txt; fi
    if maestro test --test-output-dir "out/m$i" flow.yaml >"out/m$i.txt" 2>&1; then r=ok; rm -rf "out/m$i" "out/m$i.txt"; else r=FAILED; fi
    echo "EXP maestro $i $r" >>out/result.txt
done
cp /tmp/adb.*.log out/ 2>/dev/null
exit 0
