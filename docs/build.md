# Build and test

Use JDK 17, Android SDK platform 36, Build Tools 35.0.0, Node.js 22+ and npm. Set ANDROID_HOME and JAVA_HOME. Run the wrapper from this repository. A clean checkout needs public access to the Gradle distribution, Google Maven, Maven Central, the plugin portal and the npm registry. The app does not require Google Play Services at runtime.

```sh
bash scripts/check-source.sh
node scripts/check-dependencies.mjs
bash scripts/test-release-version.sh
./gradlew --no-daemon clean lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
./gradlew connectedDebugAndroidTest
```

On Windows use gradlew.bat and Git Bash for shell scripts. Use a disposable device or emulator for instrumentation. Outputs are app/build/outputs/apk/debug/app-debug.apk and app/build/outputs/apk/release/app-release-unsigned.apk. Debug installs have an independent .debug ID. Stdout reports and lint HTML live in app/build/reports. Never sign a public APK with a debug key.

Dependency checks cover wrapper checksums, pinned actions, catalog versions and npm integrity. npm ci runs with lifecycle scripts disabled. Formatting covers whitespace and final newlines. Android Lint provides static analysis. Review dependency diffs and license changes before accepting an automated upgrade.

Release builds exclude the generated VCS stamp so build output from a Git checkout also matches a source archive. Preserve provenance separately with the immutable release tag, exact commit and verified checksum.
