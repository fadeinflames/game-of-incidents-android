<img src="fastlane/metadata/android/en-US/images/icon.png" width="74" alt="!">

# Game of Incidents for Android

[Русский](README.md) · [Training platform](https://game.fadeinflames.xyz) · [Server source](https://github.com/fadeinflames/game-of-incidents)

[![Android CI](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml/badge.svg)](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml) [![Android 8+](https://img.shields.io/badge/Android-8%2B-356344)](app/build.gradle.kts) [![Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

Investigate incidents in live Linux or Kubernetes labs. Open a shell, test your hypothesis, get a score and read the debrief. Sign into the same server on your computer to continue the attempt.

<img src="docs/screenshots/connect.png" width="30%" alt="Server selection"> <img src="docs/screenshots/catalog-dark.png" width="30%" alt="Catalog and warm-up"> <img src="docs/screenshots/incident.png" width="30%" alt="Incident brief">

Beta.3 on the Android 16 emulator in Russian. The catalog and brief show sample data.

- Search terminal output, pin observations, edit drafts per tab and compare criteria across consecutive checks.
- On compatible servers, practice metrics, code, selectors and SQL in short warm-ups. Review mistakes in the app or the browser.
- Filter the catalog by available time, technology and progress. Save favorites and choose guided or independent practice.
- Three shells, Ctrl and Alt modifiers, a command editor and paste review. View Grafana on supported installations.
- English and Russian UI, with materials in the language supplied by the server. System, light, dark and AMOLED themes. Google Play Services are optional.

## Install

[Download 0.1.0-beta.3 APK](https://github.com/fadeinflames/game-of-incidents-android/releases/download/v0.1.0-beta.3/game-of-incidents.apk) · [SHA-256](https://github.com/fadeinflames/game-of-incidents-android/releases/download/v0.1.0-beta.3/game-of-incidents.apk.sha256) · [Release notes](https://github.com/fadeinflames/game-of-incidents-android/releases/tag/v0.1.0-beta.3)

[![Add to Obtainium (beta)](https://img.shields.io/badge/Add_to_Obtainium-beta-304e76)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22ru.sresh.gameofincidents%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ffadeinflames%2Fgame-of-incidents-android%22%2C%22author%22%3A%22fadeinflames%22%2C%22name%22%3A%22Game%20of%20Incidents%22%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Atrue%7D%22%7D) · [How to install with Obtainium](#updates)

This is a prerelease for Android 8 and newer. Open the APK from Downloads and allow installation from that source if Android asks. You can revoke that permission afterwards. The app uses the project's long-term signing certificate. Pre-publication test builds have a different signer.

**To build from source**, install JDK 17, Android SDK 36, Build Tools 35.0.0, Node.js and npm.

```sh
./gradlew clean lintDebug testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use `gradlew.bat` on Windows. See the [build guide](docs/build.md). On iPhone or iPad, open the [installation guide](https://game.fadeinflames.xyz/install) or `/install` on your updated server in Safari. See Apple's instructions for [iPhone](https://support.apple.com/guide/iphone/iphea86e5236/ios) and [iPad](https://support.apple.com/guide/ipad/ipad8f1f7a29/ipados).

## Connect

Tap **Connect**. Starting with beta.3, the app automatically replaces the previous official address with `https://game.fadeinflames.xyz`. Sign in again after the switch.

For a self-hosted installation, tap **Other server or QR code** and enter an HTTPS origin or select a QR image containing that origin. Saved custom servers remain in the list. The server must support [API v1](docs/api-self-hosted.md). The lab timer keeps running when the phone is locked.

## Updates

On your phone, tap **Add to Obtainium** above and confirm the import. Open Game of Incidents in Obtainium and pull down to refresh. You should see the release version and the Install button.

To add it manually, paste `https://github.com/fadeinflames/game-of-incidents-android` into Add app. Under Release options, enable **Include prereleases** before tapping Add. If you already track this app, edit its settings and refresh instead. Only the beta is available, so leaving this option off hides the only release.

Select external updates in your GOI profile. The built-in checker only queries stable releases. The F-Droid repository and catalog entry are unpublished.

[![Release](https://img.shields.io/github/v/release/fadeinflames/game-of-incidents-android?include_prereleases)](https://github.com/fadeinflames/game-of-incidents-android/releases) [![Downloads](https://img.shields.io/github/downloads/fadeinflames/game-of-incidents-android/total)](https://github.com/fadeinflames/game-of-incidents-android/releases)

[Distribution](docs/distribution.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md) · [Apache 2.0](LICENSE)
