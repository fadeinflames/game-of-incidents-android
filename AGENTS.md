# Project instructions

- Keep Android release changes inside this repository; do not copy private platform content, secrets, customer data, or internal URLs here.
- `version.properties` is the only version source. Preserve application ID and monotonically increase `versionCode`.
- Never expose signing keys to pull request jobs. Do not publish without explicit owner approval.
- Run `./gradlew clean lintDebug testDebugUnitTest assembleDebug` for relevant changes.
- Keep release sources aligned with the tested public project; do not claim a release, F-Droid listing, Obtainium validation, or device test that has not happened.
