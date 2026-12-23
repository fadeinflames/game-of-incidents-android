# Update channels

The [first public beta](https://github.com/fadeinflames/game-of-incidents-android/releases/tag/v0.1.0-beta.1) is distributed as a GitHub prerelease. The Android package is `ru.sresh.gameofincidents`. The SHA-256 fingerprint of the developer signing certificate is `2be46d7f43744345d793859fa58166fa06dd8d4a2b6e4f1132c74e18333ad917`. Check the signer with `apksigner verify --print-certs game-of-incidents.apk`. The APK checksum is specific to each release. Use one universal APK and one developer certificate across official releases and the project F-Droid repository.

**Obtainium.** The [beta button in the README](../README.en.md#install) uses the [Obtainium config import link](https://wiki.obtainium.imranr.dev/deep_links/). It sets `includePrereleases` for this app only. Confirm the import, open Game of Incidents in Obtainium and pull down to fetch the release. The version may be unknown until this first refresh.

For manual setup, paste `https://github.com/fadeinflames/game-of-incidents-android` into Add app. Under GitHub → Release options, enable **Include prereleases** before tapping Add. The default filter finds no matching release while only the beta is published. To switch to stable updates once a stable version ships, turn the same option off. Keep a single source for the package and select external updates in the GOI profile.

**GitHub.** The app defaults to manual checks. GitHub and manual modes query the latest stable endpoint only on demand using ETag. External and disabled modes do not poll. Review a release in the browser. App permissions do not allow unattended installation.

**F-Droid.** See the [operator runbook](fdroid-runbook.md) and [catalog submission notes](../fdroiddata/README.md). A different signing certificate generally requires uninstalling first, which removes local settings. Never promise cross-channel updates without verifying the APK signer.

**Android App Links.** The app handles `https://game.fadeinflames.xyz/scenarios/{id}` and `/sessions/{id}`. To enable verified links on Android, serve the [release association file](assetlinks.json) at `/.well-known/assetlinks.json` from that HTTPS origin with the Android package `ru.sresh.gameofincidents`, relation `delegate_permission/common.handle_all_urls`, and the SHA-256 signing certificate fingerprint above. Serve valid JSON over HTTPS without redirects. Android verification is a server-side prerequisite; changing the manifest alone does not verify the domain.
