#!/usr/bin/env bash
set -euo pipefail
[[ $# == 5 ]] || { echo "usage: $0 signed.apk fdroid-root apk-cert-sha256 file-sha256 index-cert-sha256" >&2; exit 2; }
[[ -f "$2/config.yml" ]]
index_cert="$(echo "$5" | tr -d ':' | tr '[:lower:]' '[:upper:]')"
[[ "$index_cert" =~ ^[0-9A-F]{64}$ && "$index_cert" != "$(echo "$3" | tr -d ':' | tr '[:lower:]' '[:upper:]')" ]]
bash "$(dirname "$0")/stage-fdroid-apk.sh" "$1" "$2" "$3" "$4"
(cd "$2" && fdroid update --pretty)
python3 "$(dirname "$0")/verify-index.py" "$2/repo" "$index_cert" "$4"
