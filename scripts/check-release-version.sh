#!/usr/bin/env bash
set -euo pipefail
usage() { echo "usage: $0 <tag> [version.properties]" >&2; exit 2; }
[[ $# -ge 1 && $# -le 2 ]] || usage
tag="$1"
properties="${2:-version.properties}"
[[ "$tag" =~ ^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(-(beta|rc)\.(0|[1-9][0-9]*))?$ ]] || { echo "invalid SemVer release tag: $tag" >&2; exit 1; }
[[ -f "$properties" ]] || { echo "missing version file: $properties" >&2; exit 1; }
version="$(sed -n 's/^versionName=//p' "$properties")"
code="$(sed -n 's/^versionCode=//p' "$properties")"
[[ "$version" == "${tag#v}" ]] || { echo "tag and versionName differ" >&2; exit 1; }
[[ "$code" =~ ^[1-9][0-9]*$ ]] || { echo "versionCode must be a positive integer" >&2; exit 1; }
# Compare every release tag, including beta/RC, when history is available.
if git rev-parse --verify HEAD >/dev/null 2>&1; then
  max=0
  while IFS= read -r previous; do
    [[ -n "$previous" && "$previous" != "$tag" ]] || continue
    old="$(git show "$previous:version.properties" 2>/dev/null | sed -n 's/^versionCode=//p' | head -1 || true)"
    [[ "$old" =~ ^[1-9][0-9]*$ ]] || continue
    (( old > max )) && max="$old"
  done < <(git tag --list "v*" 2>/dev/null || true)
  (( code > max )) || { echo "versionCode $code must exceed prior tagged versionCode $max" >&2; exit 1; }
fi
printf 'versionName=%s\nversionCode=%s\n' "$version" "$code"
