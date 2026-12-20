#!/usr/bin/env bash
set -euo pipefail
script="$(cd "$(dirname "$0")" && pwd)/check-release-version.sh"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
props="$tmp/version.properties"
printf 'versionName=0.1.0-beta.1\nversionCode=1\n' > "$props"
"$script" v0.1.0-beta.1 "$props" >/dev/null
if "$script" v0.1.0 "$props" >/dev/null 2>&1; then echo 'mismatch unexpectedly passed' >&2; exit 1; fi
printf 'versionName=1.0.0-rc.1\nversionCode=8\n' > "$props"
"$script" v1.0.0-rc.1 "$props" >/dev/null
if "$script" v01.0.0 "$props" >/dev/null 2>&1; then echo 'invalid SemVer unexpectedly passed' >&2; exit 1; fi
repo="$tmp/repo"
mkdir "$repo"; cd "$repo"; git init -q; git config user.name test; git config user.email test@example.invalid
printf 'versionName=1.0.0-beta.1\nversionCode=8\n' > version.properties; git add .; git commit -qm first; git tag v1.0.0-beta.1
printf 'versionName=1.0.0\nversionCode=8\n' > version.properties; git add .; git commit -qm second; git tag v1.0.0
if "$script" v1.0.0 version.properties >/dev/null 2>&1; then echo 'non-increasing versionCode unexpectedly passed' >&2; exit 1; fi
printf 'versionName=1.0.0\nversionCode=9\n' > version.properties
"$script" v1.0.0 version.properties >/dev/null
echo 'release version script checks passed'
