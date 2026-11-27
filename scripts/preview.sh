#!/usr/bin/env bash
# Render the widget views to PNGs (no Notification Center needed): scripts/preview.sh [out dir]
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="${1:-tmp/preview}"
xcodegen generate >/dev/null
xcodebuild -project Tideline.xcodeproj -scheme TidelinePreview -configuration Debug -derivedDataPath build \
    CODE_SIGN_IDENTITY=- build >/dev/null
build/Build/Products/Debug/TidelinePreview "$OUT"
