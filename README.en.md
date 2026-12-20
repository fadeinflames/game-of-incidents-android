<img src="fastlane/metadata/android/en-US/images/icon.png" width="74" alt="!">

# Game of Incidents for Android

[Русский](README.md) · [Training platform](https://game.sresh.ru) · [Server source](https://github.com/fadeinflames/game-of-incidents)

[![Android CI](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml/badge.svg)](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml) [![Android 8+](https://img.shields.io/badge/Android-8%2B-356344)](app/build.gradle.kts) [![Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

Investigate incidents in live Linux or Kubernetes labs. Open a shell, test your hypothesis, get a score and read the debrief. Sign into the same server on your computer to continue the attempt.

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="30%" alt="GOI"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="30%" alt="Nginx · 502"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="30%" alt="TTY">

- Filter the catalog by available time, technology and progress. Save favorites and choose guided or independent practice.
- Three shells, Ctrl and Alt modifiers, a command editor and paste review. View Grafana on supported installations.
- English and Russian UI, with materials in the language supplied by the server. System, light, dark and AMOLED themes. Google Play Services are optional.

## Install from source

There is no public release yet. Install JDK 17, Android SDK 36, Build Tools 35.0.0, Node.js and npm.

```sh
./gradlew clean lintDebug testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use `gradlew.bat` on Windows. See the [build guide](docs/build.md). On iPhone or iPad, open `/install` on your updated server in Safari. See Apple's instructions for [iPhone](https://support.apple.com/guide/iphone/iphea86e5236/ios) and [iPad](https://support.apple.com/guide/ipad/ipad8f1f7a29/ipados).

## Connect

Confirm the official address `https://game.sresh.ru`, enter an HTTPS origin or select a QR image containing that origin. The server must support [API v1](docs/api-self-hosted.md). Older deployments may require an upgrade. Change servers in your profile. The lab timer keeps running when the phone is locked.

## Planned distribution

The following targets are for the first authorized release. Add `https://github.com/fadeinflames/game-of-incidents-android` to Obtainium as a GitHub source. Use its prerelease setting to opt into beta releases. Stable releases will provide a single universal APK. The F-Droid repository and catalog entry are unpublished.

[![Release](https://img.shields.io/github/v/release/fadeinflames/game-of-incidents-android)](https://github.com/fadeinflames/game-of-incidents-android/releases/latest) [![Downloads](https://img.shields.io/github/downloads/fadeinflames/game-of-incidents-android/total)](https://github.com/fadeinflames/game-of-incidents-android/releases)

[![Add to Obtainium](https://img.shields.io/badge/Add_to-Obtainium-304e76)](obtainium://add/https%3A%2F%2Fgithub.com%2Ffadeinflames%2Fgame-of-incidents-android)

[Distribution](docs/distribution.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md) · [Apache 2.0](LICENSE)
