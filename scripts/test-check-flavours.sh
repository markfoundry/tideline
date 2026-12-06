#!/usr/bin/env bash
# Checks that scripts/check-flavours.sh fails closed: a missing, empty or corrupt APK must be an error, not a pass.
# With both release APKs built it also checks the real answers.
#   scripts/test-check-flavours.sh <build-tools dir> [<play apk> <direct apk>]
set -uo pipefail
cd "$(dirname "$0")/.."

tools="${1:?usage: scripts/test-check-flavours.sh <build-tools dir> [<play apk> <direct apk>]}"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fail=0

must_fail() { # must_fail <what> <args...>
  local what="$1" out
  shift
  if out=$(scripts/check-flavours.sh "$tools" "$@" 2>&1); then
    echo "FAIL: $what passed the check: $out"
    fail=1
  fi
}

must_pass() {
  local what="$1" out
  shift
  out=$(scripts/check-flavours.sh "$tools" "$@" 2>&1) || { echo "FAIL: $what was refused: $out"; fail=1; }
}

: > "$work/empty.apk"
head -c 4096 /dev/urandom > "$work/garbage.apk"
# A real zip that is not an APK: no manifest and no dex.
(cd "$work" && echo hello > note.txt && zip -q nodex.apk note.txt)

for kind in --play --direct; do
  must_fail "a missing APK ($kind)" "$kind" "$work/not-there.apk"
  must_fail "an empty APK ($kind)" "$kind" "$work/empty.apk"
  must_fail "a corrupt APK ($kind)" "$kind" "$work/garbage.apk"
  must_fail "a zip with no manifest or dex ($kind)" "$kind" "$work/nodex.apk"
done
must_fail "a missing play APK beside a missing direct APK" "$work/not-there.apk" "$work/also-not-there.apk"

if [ "$#" -ge 3 ]; then
  play="$2"
  direct="$3"
  must_pass "the play and direct APKs" "$play" "$direct"
  must_fail "the two APKs swapped" "$direct" "$play"
  must_fail "the play APK as the direct build" --direct "$play"
  must_fail "the direct APK as the play build" --play "$direct"
  # An APK that lost its dex files must not read as "0 updater classes".
  cp "$play" "$work/stripped.apk"
  zip -q -d "$work/stripped.apk" 'classes*.dex'
  must_fail "a play APK with its dex files removed" --play "$work/stripped.apk"
  must_fail "a missing play APK beside the real direct APK" "$work/not-there.apk" "$direct"
fi

if [ "$fail" -eq 0 ]; then echo "check-flavours: all cases pass"; else exit 1; fi
