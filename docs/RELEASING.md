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
APK still builds unsigned.

Verify the artifact before publishing:

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk

$ANDROID_HOME/build-tools/36.0.0/aapt2 dump badging \
  app/build/outputs/apk/release/app-release.apk | head -4
```

The release must not contain `application-debuggable`.

## Publish to GitHub

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add the release to `CHANGELOG.md`.
3. Build and verify.
4. Commit, tag, and create the release:

```bash
git tag -a v0.1.0 -m "Health Center 0.1.0"
git push origin v0.1.0
gh release create v0.1.0 \
  --title "Health Center 0.1.0" \
  --notes-file release-notes.md \
  dist/health-center-0.1.0.apk \
  dist/health-center-0.1.0.aab \
  dist/SHA256SUMS.txt
```

The APK is for direct installation. The AAB is for a store such as Google Play; it is not
installable on a phone by itself.
