#!/usr/bin/env bash
# Builds the debug APK and installs it over USB or wireless debugging, keeping the app's data.
#
#   scripts/install.sh                  # the one device adb already sees
#   scripts/install.sh 192.168.1.20:5555
#
# The address can also come from ADB_ADDRESS, or from adb.address=host:port in local.properties.
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ -z "${JAVA_HOME:-}" && -d /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ]]; then
    export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
fi

adb="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}/platform-tools/adb"
[[ -x "$adb" ]] || adb="$(command -v adb)"

address="${1:-${ADB_ADDRESS:-}}"
if [[ -z "$address" && -f local.properties ]]; then
    address="$(sed -n 's/^adb\.address=//p' local.properties | tail -n 1)"
fi

target=()
if [[ -n "$address" ]]; then
    "$adb" connect "$address" >/dev/null
    target=(-s "$address")
fi
# ${target[@]+...} keeps bash 3.2 (macOS) happy when no address is set.
"$adb" ${target[@]+"${target[@]}"} get-state >/dev/null

./gradlew assembleDebug
"$adb" ${target[@]+"${target[@]}"} install -r app/build/outputs/apk/debug/app-debug.apk
"$adb" ${target[@]+"${target[@]}"} shell am start -n dev.personalspace.launcher/.MainActivity
