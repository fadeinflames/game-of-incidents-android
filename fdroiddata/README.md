# Catalog application checklist

The adjacent .yml.in is a draft for the first stable tag. Replace all four placeholders from the signed release and version.properties. Supply the immutable full commit ID and **APK developer** fingerprint. Do not substitute the repository index key. Rename to metadata/ru.sresh.gameofincidents.yml in a separate fdroiddata checkout.

- Check the current [Inclusion Policy](https://f-droid.org/en/docs/Inclusion_Policy/), [Anti-Features](https://f-droid.org/en/docs/Anti-Features/) and [metadata reference](https://f-droid.org/en/docs/Build_Metadata_Reference/). The server has a public self-hosted implementation. The app uses no advertising, analytics or mandatory proprietary service. GitHub update checks require an explicit action. Disclose the default service, update links and optional dashboard dependencies to reviewers. Confirm whether any Anti-Features apply.
- Review transitive Android dependencies and the two MIT xterm assets. npm ci uses an integrity-locked source, disables lifecycle scripts and requires network during dependency resolution. Confirm the F-Droid builder can resolve it and whether reviewers require rebuilding the distributed JS bundles from TypeScript. Validate build tools and Node versions in the target image. Do not submit while these checks are open.
- Inspect fastlane/metadata/android/{en-US,ru-RU} and update screenshots and changelogs. Run fdroid rewritemeta, fdroid lint, fdroid checkupdates and fdroid build --test for this package in a clean fdroiddata environment. Review the proposed update for a beta tag and a stable tag. Only stable tags must match.
- Compare two independent clean source trees using JDK 17 and the same SDK. Run `./gradlew clean assembleRelease --no-build-cache --rerun-tasks` and compare the two unsigned APKs. Verify the signed artifact using [F-Droid's reproducibility procedure](https://f-droid.org/en/docs/Reproducible_Builds/).

```sh
cmp first.apk second.apk
apksigcopier compare --unsigned game-of-incidents.apk second.apk
apksigcopier copy game-of-incidents.apk second.apk reconstructed.apk
apksigner verify --verbose --print-certs reconstructed.apk
cmp game-of-incidents.apk reconstructed.apk
```

Binaries and AllowedAPKSigningKeys request the original signature. A mismatched signer cannot be assumed compatible with a developer-signed install. Resolve all differences before filing. Only after owner approval, open a merge request with build evidence and dependency notes. Inclusion depends on the F-Droid maintainers.
