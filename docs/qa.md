# Local test reports

## Interface and server migration · 2026-12-23

Local debug build on an isolated Android 16 emulator during development of 0.1.0-beta.3.

| Check | Result and boundary |
| --- | --- |
| Build | Clean debug build, 12 JVM tests passed, Android Lint reported 0 errors and 42 warnings. Wrapper checksums and dependency pins passed. |
| Interface | All 16 instrumentation tests passed at 360 dp in Russian and 390 dp in English with 115% font scale. The [screenshots](../README.en.md) use the emulator, with synthetic catalog and brief data. |
| Terminal | Switched between two local WebViews, focus mode and the brief. The test samples the rendered Check button to catch WebView overlap. The test server denies terminal tickets, so this covers layout and tab state only. |
| Official host | The app reached the login form over HTTPS. The unauthenticated API returned a version 1 response with HTTP 401. The install page returned 200. No credentials were submitted. |
| Links | Package-targeted Android intents for scenarios and sessions reached the debug app. The new host returned HTTP 404 for `/.well-known/assetlinks.json`. [Domain verification](distribution.md) remains pending. |

This run did not cover a physical device, a signed upgrade, a live shell or grading. The live lab results below apply to the earlier build.

## Local test report · 2026-12-20

Build target 36, minimum 26, JDK 17, Gradle 8.13, Kotlin 2.2.21 and Build Tools 35.0.0. Run the commands in [build.md](build.md), [release.md](release.md) and [the reproducibility checklist](../fdroiddata/README.md).

| Check | Result and boundary |
| --- | --- |
| JVM and UI | 2 protocol tests and 3 Compose instrumentation tests passed. Android Lint reported 0 errors and 40 warnings including dependency versions, feature annotations and Kotlin suggestions. |
| Live lab | Android API 36 emulator, separate QA build with test CA for the lab host only. Server selection, login, search, case startup, 502 from a live container, three PTYs, two grading requests, 4/4 criteria and 100 points. History matched the desktop session ID. Continued a desktop attempt after restarting the app. Final account/cache and display changes were retested by opening the result in history. |
| Terminal | Typed a diagnostic command by simulated on-screen key taps. Additional commands used Android input events. Tested 5 IME cycles, 46 columns by 18 rows, 8,000 lines, vi, nano, less and top. The image supplied vi rather than a full vim installation. Checked a wide emulator viewport. No physical tablet or folding device was tested. |
| Update | Installed a test-signed code 1 APK and upgraded to code 2. Android rejected the incompatible signer. Session and server preference persistence were exercised on a separate debug update. QA trust configuration is absent from both deliverable builds. |
| Reproducibility | Two independent clean trees on one host shared dependency caches. Release builds exclude the automatically generated VCS stamp. Otherwise a Git clone and an identical source archive differ in META-INF/version-control-info.textproto. With preserved ZIP alignment, apksigcopier 1.1.1 transferred the signature byte-for-byte, apksigner verified v2/v3 and cmp passed. The F-Droid build farm was not used. |
| Repository | fdroidserver 2.4.6 in an isolated Linux environment, disposable index signer. Verified entry.jar, index-v2 digest and exact APK bytes. Beta rejection tested separately in the stable staging script. No public repository, release or inclusion. |
| Obtainium | Version 1.7.6 opened the encoded add link, detected GitHub and filled the exact proposed repository. Include prereleases was off by default. Published release discovery and updates are pending. |

Run these checks again on final release candidates. Test background/foreground transitions, airplane mode during a check and during a hint purchase, revoked credentials and switching two independent accounts. Ensure a second account cannot read another user's attempt or dashboard, and access ends after expiry. Follow the [remaining device checks](../ROADMAP.md).
