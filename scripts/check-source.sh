#!/usr/bin/env bash
set -euo pipefail

wrapper_jar='gradle/wrapper/gradle-wrapper.jar'
wrapper_properties='gradle/wrapper/gradle-wrapper.properties'
expected_wrapper_sha256='81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f'

[[ -f "$wrapper_jar" && -f "$wrapper_properties" ]] || { echo 'Gradle Wrapper files are missing' >&2; exit 1; }
actual_wrapper_sha256="$(sha256sum "$wrapper_jar" | cut -d ' ' -f 1)"
[[ "$actual_wrapper_sha256" == "$expected_wrapper_sha256" ]] || {
  echo "Unexpected Gradle 8.13 Wrapper JAR checksum: $actual_wrapper_sha256" >&2
  exit 1
}
grep -Fqx 'distributionSha256Sum=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78' "$wrapper_properties" || {
  echo 'Gradle 8.13 binary distribution checksum is missing or changed' >&2
  exit 1
}
grep -Fqx 'distributionUrl=https\://services.gradle.org/distributions/gradle-8.13-bin.zip' "$wrapper_properties" || {
  echo 'Expected Gradle 8.13 binary distribution' >&2
  exit 1
}
echo 'Gradle 8.13 wrapper and distribution checksums passed'
