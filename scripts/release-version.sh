#!/usr/bin/env bash
# Turns a release tag (v1.2.3, v0.2.0-rc1) or a plain version into the values the builds need.
# Prints key=value lines (safe to append to $GITHUB_OUTPUT):
#   version     the tag without the leading v; used as MARKETING_VERSION and versionName
#   build       major*10000 + minor*100 + patch; used as CURRENT_PROJECT_VERSION and versionCode
#   prerelease  true when the version has a hyphen suffix (-rc1, -dryrun)
# A prerelease shares the build number of its final version, so 1.2.0-rc1 and 1.2.0 never outrank 1.1.99.
set -euo pipefail

raw="${1:-}"
[[ -n "$raw" ]] || { echo "usage: scripts/release-version.sh <tag or version>" >&2; exit 2; }
version="${raw#v}"

num='(0|[1-9][0-9]*)'
re="^${num}\\.${num}\\.${num}(-[0-9A-Za-z]+(\\.[0-9A-Za-z]+)*)?\$"
[[ "$version" =~ $re ]] || { echo "release-version: '$raw' is not vMAJOR.MINOR.PATCH[-suffix]" >&2; exit 1; }

major="${BASH_REMATCH[1]}" minor="${BASH_REMATCH[2]}" patch="${BASH_REMATCH[3]}" suffix="${BASH_REMATCH[4]}"
# A minor or patch of 100+ would collide with the next minor or major (0.1.100 vs 0.2.0).
if (( ${#major} > 4 || ${#minor} > 2 || ${#patch} > 2 )); then
    echo "release-version: '$raw' is out of range (major <= 9999, minor and patch <= 99)" >&2
    exit 1
fi
build=$(( major * 10000 + minor * 100 + patch ))
(( build >= 1 )) || { echo "release-version: '$raw' gives build number 0" >&2; exit 1; }

echo "version=$version"
echo "build=$build"
if [[ -n "$suffix" ]]; then echo "prerelease=true"; else echo "prerelease=false"; fi
