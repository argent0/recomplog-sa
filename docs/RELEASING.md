# Releasing

## Version bump

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add `fastlane/metadata/android/{en-US,es-AR}/changelogs/<versionCode>.txt`.
3. Commit, tag `v<versionName>`, push the tag. F-Droid's checkupdates sees
   the tag (`UpdateCheckMode: Tags`) and adds the build
   (`AutoUpdateMode: Version`).

## The GitHub APK

### Options

| | Unsigned APK | APK signed with your own release key |
|---|---|---|
| Installable as is | No: Android refuses unsigned APKs | Yes |
| Key to look after | None | A keystore plus a backup; losing it means no updates for existing installs |
| Same signature as F-Droid | No | Yes, if F-Droid verifies the build (below) |
| Switch between GitHub and F-Droid installs | No | Yes, when F-Droid ships your signature |

An unsigned APK only helps people who will re-sign it themselves, so it is
not a real download for users.

### Recommendation: sign with your own key, and let F-Droid verify it

The release build is reproducible (see "Reproducibility" below), so
F-Droid can build from source, check that the result matches your signed
APK byte for byte apart from the signature, and then publish **your**
signed APK. GitHub and F-Droid users then get the same signature and can
move between the two sources without uninstalling.

If you would rather not hold a key, publish nothing on GitHub except the
source and point people at F-Droid, which signs with its own key. Do not
ship an APK signed with a throwaway key: users who install it can never
upgrade to the F-Droid build without uninstalling and losing their data.

### Creating the key (you, once, offline)

Nothing in this repository creates or stores a key. On your own machine:

```bash
keytool -genkeypair -v -keystore ~/keys/recomplog-release.jks \
  -alias recomplog -keyalg RSA -keysize 4096 -validity 10000
```

Back the keystore and both passwords up somewhere other than this
machine. Never commit it; `.gitignore` does not need to know about it
because it lives outside the tree.

### Signing a release (you, per release)

```bash
git checkout v0.1.0 && git submodule update --init
./gradlew clean assembleRelease
BT=$ANDROID_HOME/build-tools/35.0.0
$BT/zipalign -c -P 16 -v 4 app/build/outputs/apk/release/app-release-unsigned.apk
$BT/apksigner sign --ks ~/keys/recomplog-release.jks --ks-key-alias recomplog \
  --out recomplog-0.1.0.apk app/build/outputs/apk/release/app-release-unsigned.apk
$BT/apksigner verify --print-certs recomplog-0.1.0.apk   # note the SHA-256 digest
sha256sum recomplog-0.1.0.apk > recomplog-0.1.0.apk.sha256
```

Attach `recomplog-0.1.0.apk` and the `.sha256` file to the GitHub release,
and put the certificate SHA-256 in the release notes.

### Telling F-Droid about it

Add to the fdroiddata recipe (`docs/fdroid/io.github.argent0.recomplog.yml`):

```yaml
Binaries: https://github.com/argent0/recomplog-sa/releases/download/v%v/recomplog-%v.apk
AllowedAPKSigningKeys: <certificate SHA-256, lowercase hex, no colons>
```

F-Droid then downloads your APK for each version, compares it with its own
build, and publishes yours if they match. If they ever stop matching, that
version is not published until the cause is fixed, so keep building
releases from a clean checkout of the tag with the pinned toolchain.

The first F-Droid release can also go out without `Binaries`, signed by
F-Droid. Adding `Binaries` later switches the signature, which forces
existing F-Droid users to uninstall, so decide before the first merge
request is merged.

## Reproducibility

`app/build.gradle.kts` maps the checkout path and `$CARGO_HOME` to fixed
prefixes when building the Rust bridge (`--remap-path-prefix`), because
panic messages otherwise embed the build directory. Two clean clones in
different directories produce byte-identical unsigned APKs.

Keep these pinned so builds stay comparable: Rust (`rust-toolchain.toml`),
cargo-ndk 4.1.2, NDK `29.0.14206865`, Gradle (wrapper), AGP and Kotlin
(`build.gradle.kts`), JDK 17.
