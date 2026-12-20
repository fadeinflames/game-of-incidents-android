# Owner release runbook

1. Confirm application ID availability and ownership. Freeze `ru.sresh.gameofincidents` after publication. Increase versionCode for every release including beta → RC → stable. Set versionName in version.properties. Update CHANGELOG.md and both Fastlane changelogs. Run the [build checks](build.md), fetch all tags, run `bash scripts/check-release-version.sh vX.Y.Z` and review the exact commit.
2. With explicit permission, push the immutable tag and inspect the unsigned artifact and changelog produced by release.yml. The workflow has read-only access. Signing and publication are owner-operated steps. Only enable automated signing later inside a separately reviewed, protected environment restricted to approved tags and maintainers. Do not expose keys to PRs or shared caches.
3. Keep the developer key outside Git on a controlled signing host. Use encrypted offline backups in two access-controlled locations. Test restore with a disposable APK. Record the SHA-256 certificate fingerprint independently. Keep the repository index key separate. Never pass literal passwords in shell history.
4. Use Build Tools 35.0.0. Confirm existing alignment before signing. Default apksigner realignment can change ZIP offsets and break signature transfer. With the keystore location and alias supplied by the owner, run the following in a fresh directory. Let apksigner prompt securely.

```sh
zipalign -c -P 16 4 app-release-unsigned.apk
apksigner sign --alignment-preserved true --v4-signing-enabled false --ks "$KEYSTORE" --ks-key-alias "$ALIAS" --out signed.apk app-release-unsigned.apk
apksigner verify --verbose --print-certs signed.apk
```

5. From the checkout run `bash scripts/prepare-assets.sh "$TAG" signed.apk "$APK_CERT_SHA256" "$NEW_DIRECTORY"` using the pinned lowercase digest. Verify with a second build per [fdroiddata](../fdroiddata/README.md). The script refuses an existing output directory. Review the three files game-of-incidents.apk, game-of-incidents.apk.sha256 and CHANGELOG.md.
6. Only with authorization, publish the reviewed files to GitHub Releases. Mark beta and RC as prerelease. Keep exactly one universal APK. Never replace assets under a published tag. Re-download all files into a clean directory, compare bytes, verify checksum and certificate. For a stable release, also check https://github.com/fadeinflames/game-of-incidents-android/releases/latest/download/game-of-incidents.apk and run the F-Droid staging workflow. Test fresh install and upgrade over the previous version before advertising distribution.
