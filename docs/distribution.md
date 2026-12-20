# Update channels

Only local builds exist. Confirm package ownership before publishing. The planned repository is https://github.com/fadeinflames/game-of-incidents-android. Use one universal APK and one developer certificate across official releases and the project F-Droid repository.

**Obtainium.** Paste that repository URL in Add App and select GitHub. Leave the stable source on the default release filter. To follow beta/RC, edit the source to include prereleases. Do not register two sources for the same installation. Choose external manager in the GOI profile to avoid duplicate checks. The README uses the URL-encoded [Obtainium add scheme](https://github.com/ImranR98/Obtainium/blob/main/docs/DEVELOPER_GUIDE.md). On an API 36 emulator, Obtainium 1.7.6 opened Add app with the exact repository and detected GitHub. Include prereleases was off by default. Confirm the package, single APK and signer after publication, then test a stable update and a prerelease.

**GitHub.** The app defaults to manual checks. GitHub and manual modes query the latest stable endpoint only on demand using ETag. External and disabled modes do not poll. Review a release in the browser. App permissions do not allow unattended installation.

**F-Droid.** See the [operator runbook](fdroid-runbook.md) and [catalog submission notes](../fdroiddata/README.md). A different signing certificate generally requires uninstalling first, which removes local settings. Never promise cross-channel updates without verifying the APK signer.
