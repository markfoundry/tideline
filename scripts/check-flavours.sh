#!/usr/bin/env bash
# Proves which flavour an APK is. The Google Play build must not ask to install packages or contain the updater;
# the GitHub (direct) build must have both.
#
#   scripts/check-flavours.sh <build-tools dir> <play apk> <direct apk>
#   scripts/check-flavours.sh <build-tools dir> --direct <apk>      (one APK that must be the direct build)
#   scripts/check-flavours.sh <build-tools dir> --play <apk>        (one APK that must be the play build)
#
# It fails closed: an APK that is missing, empty or unreadable, an aapt2 that fails, or dex files that cannot be
# extracted are errors, never "no permission" or "0 classes". scripts/test-check-flavours.sh proves that.
set -euo pipefail
# A failure inside $(...) must stop the script too (bash drops set -e there unless told to keep it).
shopt -s inherit_errexit 2>/dev/null || true

[ "$#" -ge 2 ] || { echo "usage: $0 <build-tools dir> (<play apk> <direct apk> | --direct <apk> | --play <apk>)" >&2; exit 2; }
tools="$1"
shift
permission="android.permission.REQUEST_INSTALL_PACKAGES"
# The updater's package as dexdump prints class descriptors.
updater="Lcom/priyanshu/tideline/update/"

fail() {
  echo "::error::$1" >&2
  exit 1
}

require_apk() {
  { [ -f "$1" ] && [ -s "$1" ] && [ -r "$1" ]; } || fail "no APK to check (missing, empty or unreadable): $1"
}

# Prints yes or no. Fails when aapt2 cannot read the APK.
has_permission() {
  local listing
  listing=$("$tools/aapt2" dump permissions "$1" 2>&1) || fail "aapt2 could not read the permissions of $1: $listing"
  # Every real APK names its package here. Without that line the output is not a permission list.
  grep -q "^package: " <<<"$listing" || fail "aapt2 printed no package for $1, so its permissions are unknown"
  if grep -q "name='$permission'" <<<"$listing"; then echo yes; else echo no; fi
}

# Prints the number of updater classes. Fails when the dex files cannot be extracted or read.
updater_classes() {
  local dir count=0 found=0 dex listing
  dir=$(mktemp -d)
  unzip -q -o "$1" 'classes*.dex' -d "$dir" >/dev/null 2>&1 || { rm -rf "$dir"; fail "could not extract the dex files of $1"; }
  for dex in "$dir"/classes*.dex; do
    [ -s "$dex" ] || continue
    found=$((found + 1))
    listing=$("$tools/dexdump" "$dex" 2>&1) || { rm -rf "$dir"; fail "dexdump could not read $(basename "$dex") of $1"; }
    count=$((count + $(grep -c "Class descriptor  : '$updater" <<<"$listing" || true)))
  done
  rm -rf "$dir"
  [ "$found" -gt 0 ] || fail "no classes*.dex in $1, so its classes are unknown"
  echo "$count"
}

check_play() {
  local classes asks
  require_apk "$1"
  asks=$(has_permission "$1") || exit 1
  [ "$asks" = no ] || fail "the play build asks for $permission: $1"
  classes=$(updater_classes "$1") || exit 1
  [ "$classes" -eq 0 ] || fail "the play build contains $classes updater classes: $1"
  echo "play build ok (no $permission, 0 updater classes): $1"
}

check_direct() {
  local classes asks
  require_apk "$1"
  asks=$(has_permission "$1") || exit 1
  [ "$asks" = yes ] || fail "the direct build does not ask for $permission, so it cannot update itself: $1"
  classes=$(updater_classes "$1") || exit 1
  [ "$classes" -gt 0 ] || fail "the direct build contains no updater classes: $1"
  echo "direct build ok ($permission, $classes updater classes): $1"
}

[ -x "$tools/aapt2" ] || fail "no aapt2 in the build-tools folder: $tools"
[ -x "$tools/dexdump" ] || fail "no dexdump in the build-tools folder: $tools"
case "$1" in
  --direct) check_direct "${2:?no APK given}" ;;
  --play) check_play "${2:?no APK given}" ;;
  *)
    check_play "$1"
    check_direct "${2:?no direct APK given}"
    ;;
esac
