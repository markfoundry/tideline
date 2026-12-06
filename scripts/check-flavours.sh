#!/usr/bin/env bash
# Proves which flavour an APK is. The Google Play build must not ask to install packages or contain the updater;
# the GitHub (direct) build must have both.
#
#   scripts/check-flavours.sh <build-tools dir> <play apk> <direct apk>
#   scripts/check-flavours.sh <build-tools dir> --direct <apk>      (one APK that must be the direct build)
#   scripts/check-flavours.sh <build-tools dir> --play <apk>        (one APK that must be the play build)
set -euo pipefail

tools="$1"
shift
permission="android.permission.REQUEST_INSTALL_PACKAGES"
# The updater's package as dexdump prints class descriptors.
updater="Lcom/priyanshu/tideline/update/"

has_permission() {
  "$tools/aapt2" dump permissions "$1" | grep -q "name='$permission'"
}

updater_classes() {
  local dir count=0 dex
  dir=$(mktemp -d)
  unzip -q -o "$1" 'classes*.dex' -d "$dir"
  for dex in "$dir"/classes*.dex; do
    count=$((count + $("$tools/dexdump" "$dex" | grep -c "Class descriptor  : '$updater" || true)))
  done
  rm -rf "$dir"
  echo "$count"
}

fail() {
  echo "::error::$1"
  exit 1
}

check_play() {
  local classes
  has_permission "$1" && fail "the play build asks for $permission: $1"
  classes=$(updater_classes "$1")
  [ "$classes" -eq 0 ] || fail "the play build contains $classes updater classes: $1"
  echo "play build ok (no $permission, 0 updater classes): $1"
}

check_direct() {
  local classes
  has_permission "$1" || fail "the direct build does not ask for $permission, so it cannot update itself: $1"
  classes=$(updater_classes "$1")
  [ "$classes" -gt 0 ] || fail "the direct build contains no updater classes: $1"
  echo "direct build ok ($permission, $classes updater classes): $1"
}

case "$1" in
  --direct) check_direct "$2" ;;
  --play) check_play "$2" ;;
  *)
    check_play "$1"
    check_direct "$2"
    ;;
esac
