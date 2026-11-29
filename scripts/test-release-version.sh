#!/usr/bin/env bash
# Checks scripts/release-version.sh. Usage: scripts/test-release-version.sh
set -uo pipefail
cd "$(dirname "$0")/.."

fail=0
expect() { # expect <input> <expected output, lines joined by |> ; "!" expects a rejection
    local out status
    out=$(scripts/release-version.sh "$1" 2>/dev/null); status=$?
    if [[ "$2" == "!" ]]; then
        [[ $status -ne 0 ]] || { echo "FAIL: '$1' should be rejected"; fail=1; }
    else
        out=${out//$'\n'/|}
        [[ $status -eq 0 && "$out" == "$2" ]] || { echo "FAIL: '$1' gave '$out' (status $status), wanted '$2'"; fail=1; }
    fi
}

expect v0.1.0 "version=0.1.0|build=100|prerelease=false"
expect 1.2.3 "version=1.2.3|build=10203|prerelease=false"
expect v0.2.3-dryrun "version=0.2.3-dryrun|build=203|prerelease=true"
expect v1.0.0-rc.1 "version=1.0.0-rc.1|build=10000|prerelease=true"
expect v0.10.0 "version=0.10.0|build=1000|prerelease=false"
expect v12.34.56 "version=12.34.56|build=123456|prerelease=false"
expect "" "!"
expect v1.2 "!"
expect v1.2.3.4 "!"
expect vfoo.bar.baz "!"
expect v01.2.3 "!"
expect v0.0.0 "!"
expect v0.1.100 "!"
expect v0.100.0 "!"
expect v10000.0.0 "!"
expect v1.2.3- "!"
expect "v1.2.3 " "!"

[[ $fail -eq 0 ]] && echo "release-version: all cases pass"
exit $fail
