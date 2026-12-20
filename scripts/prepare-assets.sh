#!/usr/bin/env bash
set -euo pipefail
[[ $# == 4 ]] || { echo "usage: $0 tag signed.apk certificate-sha256 new-directory" >&2; exit 2; }
bash scripts/check-release-version.sh "$1"
if [[ -n "${ANDROID_SDK_ROOT:-}" ]]; then
  export PATH="$ANDROID_SDK_ROOT/build-tools/35.0.0:$PATH"
fi
cert=$(apksigner verify --print-certs "$2" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
[[ "$cert" =~ ^[a-f0-9]{64}$ && "$cert" == "$3" ]] || { echo "Unexpected signer" >&2; exit 1; }
code=$(sed -n 's/^versionCode=//p' version.properties)
pkg=$(aapt dump badging "$2" | sed -n '/^package: /p')
[[ "$pkg" == "package: name='ru.sresh.gameofincidents' versionCode='$code' versionName='${1#v}' "* ]]
mkdir -- "$4"
cp -- "$2" "$4/game-of-incidents.apk"
cp -- CHANGELOG.md "$4/CHANGELOG.md"
(cd "$4" && sha256sum game-of-incidents.apk > game-of-incidents.apk.sha256 && sha256sum -c game-of-incidents.apk.sha256)
case "$1" in *-*) echo 'prerelease' ;; *) echo 'stable' ;; esac
