#!/usr/bin/env bash
# Builds the release APK and installs it on a connected phone (USB or wireless debugging).
# With no phone connected it only builds and prints where the APK is.
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
APK=app/build/outputs/apk/direct/release/app-direct-release.apk

./gradlew assembleDirectRelease --console=plain
echo "Built $(pwd)/$APK"

devices=$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')
count=$(printf '%s' "$devices" | grep -c . || true)
if [ "$count" -eq 0 ]; then
  echo "No device connected. Pair one with: adb pair <ip:port>, then adb connect <ip:port>"
  exit 0
fi
if [ "$count" -gt 1 ] && [ -z "${ANDROID_SERIAL:-}" ]; then
  echo "Several devices connected. Pick one with ANDROID_SERIAL=<serial>:"
  echo "$devices"
  exit 1
fi

"$ADB" install -r "$APK"
echo "Installed. Open Tideline, grant notification access, then add the widget."
