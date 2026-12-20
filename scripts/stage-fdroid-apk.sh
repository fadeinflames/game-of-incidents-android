#!/usr/bin/env bash
set -euo pipefail
[[ $# == 4 ]] || { echo "usage: $0 signed.apk fdroid-root expected-apk-cert-sha256 expected-file-sha256" >&2; exit 2; }
apk="$1"
root="$2"
cert="$(echo "$3" | tr -d ':' | tr '[:upper:]' '[:lower:]')"
sha="$(echo "$4" | tr '[:upper:]' '[:lower:]')"
[[ -f "$apk" && "$cert" =~ ^[0-9a-f]{64}$ && "$sha" =~ ^[0-9a-f]{64}$ ]]
[[ "$(sha256sum "$apk" | cut -d' ' -f1)" == "$sha" ]] || { echo 'APK digest mismatch' >&2; exit 1; }
if [[ -n "${ANDROID_SDK_ROOT:-}" ]]; then
  export PATH="$ANDROID_SDK_ROOT/build-tools/35.0.0:$PATH"
fi
actual=$(apksigner verify --print-certs "$apk" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
[[ "$actual" == "$cert" ]] || { echo 'Unexpected APK signer' >&2; exit 1; }
pkg=$(aapt dump badging "$apk" | sed -n '/^package: /p')
[[ "$pkg" == "package: name='ru.sresh.gameofincidents' "* ]] || exit 1
code=$(sed -n "s/.*versionCode='\([1-9][0-9]*\)'.*/\1/p" <<< "$pkg")
version=$(sed -n "s/.*versionName='\([^']*\)'.*/\1/p" <<< "$pkg")
[[ -n "$code" && "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo 'Stable releases only' >&2; exit 1; }
mkdir -p "$root/repo"
dest="$root/repo/ru.sresh.gameofincidents_$code.apk"
[[ ! -L "$dest" ]]
cp --no-clobber -- "$apk" "$dest"
cmp -- "$apk" "$dest"
echo "$sha  $(basename "$dest")"
