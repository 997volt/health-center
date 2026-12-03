# Releasing

Health Center is distributed as a signed APK and AAB from GitHub Releases. The signing key is
**not in this repository**.

## One-time signing setup

Create a dedicated key outside the project:

```bash
keytool -genkeypair \
  -keystore ~/health-center-signing/health-center-release.jks \
  -alias health-center \
  -keyalg RSA -keysize 4096 -validity 10000
```

Then create `keystore.properties` at the repository root — it is gitignored:

```properties
storeFile=/absolute/path/health-center-signing/health-center-release.jks
storePassword=…
keyAlias=health-center
keyPassword=…
```

Back up both the keystore and its passwords somewhere offline. This key is the permanent update
identity for the app; losing it means installed builds cannot be updated in place.

## Build

```bash
./gradlew clean testDebugUnitTest lintDebug assembleRelease bundleRelease
```

If `keystore.properties` is present, Gradle signs the release APK and AAB. Without it the release
APK still builds unsigned. The release has R8 and resource shrinking enabled. The 0.5.0 APK is about 8.9 MB because it
bundles SQLCipher's native library; the 0.4.0 build was about 1.4 MB. A jump beyond that needs
investigating before publishing.

Verify the artifact before publishing:

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk

$ANDROID_HOME/build-tools/36.0.0/aapt2 dump badging \
  app/build/outputs/apk/release/app-release.apk | head -6

tools/verify-release-permissions.sh app/build/outputs/apk/release/app-release.apk
```

The release must not contain `application-debuggable`, and the permission script must report no
`INTERNET` and no permission beyond the AndroidX self permission. CI runs the same checks.

Before tagging a 0.5.0 release, install the previous release, add a reading and a medication
dose, then install the new APK over it and confirm the data is present and the database file is
SQLCipher-encrypted. The one-time upgrade is the highest-risk part of the release.

If the app is published to a store, link [PRIVACY.md](../PRIVACY.md) in the store listing. The
repository is MIT-licensed; see [LICENSE](../LICENSE) and
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Publish to GitHub

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add the release to `CHANGELOG.md`.
3. Build and verify.
4. Commit, tag, and create the release (the example uses 0.5.0):

```bash
cp app/build/outputs/apk/release/app-release.apk dist/health-center-0.5.0.apk
cp app/build/outputs/bundle/release/app-release.aab dist/health-center-0.5.0.aab
(cd dist && sha256sum health-center-0.5.0.apk health-center-0.5.0.aab > SHA256SUMS.txt)

git tag -a v0.5.0 -m "Health Center 0.5.0"
git push origin v0.5.0
gh release create v0.5.0 \
  --title "Health Center 0.5.0" \
  --notes-file release-notes.md \
  dist/health-center-0.5.0.apk \
  dist/health-center-0.5.0.aab \
  dist/SHA256SUMS.txt
```

0.5.0 is the current release; bump `versionCode`/`versionName` before building, and do not
reuse an old tag for a new artifact.

The APK is for direct installation. The AAB is for a store such as Google Play; it is not
installable on a phone by itself.
