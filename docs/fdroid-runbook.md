# Project F-Droid repository

Target after owner approval — https://fadeinflames.github.io/game-of-incidents-android/fdroid/repo/. No Pages deployment is enabled. The read-only fdroid.yml workflow takes a published stable tag and the expected APK fingerprint, downloads the release over HTTPS and stages only an APK with a matching package, version, certificate and checksum.

Use a protected Linux signing host with fdroidserver, Java 17, Python 3.10+, qrcode[pil], aapt and apksigner. Use fdroid init once outside the checkout. Verify repo_url, repo_name, repo_keyalias and the keystore location in config.yml. Configure archive_older to retain at least three releases and keep the previous repo tree between updates. Use an independent permanent index key with encrypted offline backups. Record its certificate fingerprint out of band. Never stage signing config, keystores, caches or passwords under a public root. Create metadata/ru.sresh.gameofincidents.yml with the reviewed license, source and AllowedAPKSigningKeys and include both localized metadata sets.

```sh
bash scripts/build-fdroid-index.sh "$APK" "$ROOT" "$APK_CERT" "$APK_SHA" "$INDEX_CERT"
python3 scripts/install-page.py "$ROOT/repo" "$INDEX_CERT" "$APK_SHA" --preview
```

The stable pipeline rejects prereleases. The script runs fdroid update, verifies the signed entry.json in entry.jar against the independent index fingerprint, checks the index-v2.json digest, finds the signed APK digest and recomputes it from disk. Legacy v1 signatures can use deprecated SHA-1. Do not relax JDK policy. The preview uses a reserved invalid domain. Use --stable only after verifying the real repository URL and index public key.

For approved Pages publication stage **only** the generated repo/ subtree, index.html and repo-qr.png under fdroid/. Exclude signing and working files. Re-download entry.jar, index-v2.json and the versioned APK into an empty directory, rerun verify-index.py and compare the file with the stable GitHub asset. Check the QR on another device, verify the displayed fingerprint and test an upgrade. If anything differs, stop distribution and restore the prior complete snapshot. [F-Droid repository setup](https://f-droid.org/en/docs/Setup_an_F-Droid_App_Repo/).
