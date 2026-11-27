#!/usr/bin/env bash
# Build Tideline (Release) and install it to /Applications. Usage: scripts/install.sh [uninstall]
# Signs ad-hoc by default. With an Apple ID team:
#   DEVELOPMENT_TEAM=XXXXXXXXXX CODE_SIGN_IDENTITY="Apple Development" scripts/install.sh
set -euo pipefail
cd "$(dirname "$0")/.."

APP=/Applications/Tideline.app

if [[ "${1:-}" == "uninstall" ]]; then
    pkill -x Tideline || true
    rm -rf "$APP" "$HOME/Library/Application Support/Tideline"
    echo "Removed $APP and its data."
    exit 0
fi

command -v xcodegen >/dev/null || { echo "xcodegen is missing: brew install xcodegen" >&2; exit 1; }

swift test
xcodegen generate
xcodebuild -project Tideline.xcodeproj -scheme Tideline -configuration Release -derivedDataPath build \
    CODE_SIGN_IDENTITY="${CODE_SIGN_IDENTITY:--}" ${DEVELOPMENT_TEAM:+DEVELOPMENT_TEAM="$DEVELOPMENT_TEAM"} build

pkill -x Tideline || true
rm -rf "$APP"
ditto build/Build/Products/Release/Tideline.app "$APP"
open "$APP"
echo "Installed $APP. Add the widget: click the date/time > Edit Widgets > Tideline."
