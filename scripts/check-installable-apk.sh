#!/usr/bin/env bash
# Reject Android Studio's device-targeted APKs before sharing a file.
set -euo pipefail

usage() { printf 'Usage: %s <APK file> [required ABI]\n' "$0" >&2; exit 2; }
[[ $# -ge 1 && $# -le 2 && -f $1 ]] || usage
sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
: "${sdk:?Set ANDROID_SDK_ROOT or ANDROID_HOME}"
tools=${BUILD_TOOLS_DIR:-$sdk/build-tools/36.0.0}
apk=$1
manifest=$("$tools/aapt2" dump xmltree "$apk" --file AndroidManifest.xml)
if grep -E 'android:testOnly\(.*\)=(true|-1|0xffffffff)([[:space:]]|$)' <<< "$manifest"; then
    echo 'APK is test-only. Rebuild without Android Studio injected device/ABI flags.' >&2
    exit 1
fi
badging=$("$tools/aapt2" dump badging "$apk")
if grep -Eq '^testOnly=' <<< "$badging"; then
    echo 'APK has the test-only flag.' >&2
    exit 1
fi
grep -q "^package: name='io.github.flexowneral.nonrootbridge'" <<< "$badging"
grep -q "^minSdkVersion:'34'" <<< "$badging"
grep -q '^native-code:' <<< "$badging"
if [[ $# == 2 ]]; then
    grep -F "'$2'" <<< "$(grep '^native-code:' <<< "$badging")" >/dev/null
fi
"$tools/apksigner" verify --min-sdk-version 34 --verbose "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
printf 'Verified APK signature, archive alignment, minSdkVersion and absence of the test-only flag.\n'
grep -E '^(package:|minSdkVersion:|targetSdkVersion:|application-label:|native-code:)' <<< "$badging"
