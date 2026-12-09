# Releasing Koma

Releases are built and signed by GitHub Actions, so every release is signed with the same
key no matter who tags it. Android only installs an update over an existing copy when the
signing key matches, which is what lets the in-app updater work.

## One-time setup (repo admin)

Add four repository secrets under **Settings > Secrets and variables > Actions**:

| Secret | Value |
|---|---|
| `KOMA_KEYSTORE_BASE64` | the release keystore (`.jks`), base64-encoded |
| `KOMA_KEYSTORE_PASSWORD` | keystore password |
| `KOMA_KEY_ALIAS` | key alias |
| `KOMA_KEY_PASSWORD` | key password |

Keep an offline backup of the keystore and passwords. If the key is lost, no future
release can install over existing copies; everyone would have to uninstall first.

## Cutting a release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts` and merge to `main`.
2. Tag the merge commit with `v` + `versionName` and push the tag:
   ```sh
   git tag v0.2.0
   git push origin v0.2.0
   ```
3. The **Release** workflow tests, builds `Koma-v0.2.0.apk`, and publishes the GitHub
   release. Installed apps see it on their next update check.

The workflow refuses to run if the tag doesn't match `versionName`.

## Building a signed APK locally

Create a `keystore.properties` file (gitignored) in the project root, or point the
`KOMA_KEYSTORE_PROPERTIES` environment variable at one stored elsewhere:

```properties
storeFile=/path/to/koma-release.jks
storePassword=...
keyAlias=koma
keyPassword=...
```

Then run `./gradlew assembleRelease`. Without signing details the release APK is unsigned.

## Moving from debug-signed builds

Releases up to v0.1.8 were debug-signed on one developer's machine. The first CI-signed
release cannot install over those, so users need to uninstall the old app once and
install the new one. Updates after that install in place.
