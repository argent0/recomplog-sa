# Releasing

## Version bump

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add `fastlane/metadata/android/{en-US,es-AR}/changelogs/<versionCode>.txt`.
3. Commit, tag `v<versionName>`, push the tag. F-Droid's checkupdates sees
   the tag (`UpdateCheckMode: Tags`) and adds the build
   (`AutoUpdateMode: Version`).

## Signing

**F-Droid signs the app.** F-Droid builds each tagged version from source
and signs it with its own key. The fdroiddata recipe therefore has no
`Binaries` or `AllowedAPKSigningKeys`, and this repository holds no
signing key.

## The GitHub release

By default a GitHub release carries the release notes and the source only
(GitHub adds the source archives), and points users to F-Droid for the
app.

An APK on GitHub is optional. If one is ever attached:

- It must be signed; Android will not install an unsigned APK.
- It will carry a **different signature from F-Droid's**. Android treats
  the two as different publishers: someone who installed one cannot update
  to the other without uninstalling first, which deletes the app's data
  on the device (they should export what they want to keep first).
- Say so in the release notes, and publish the signing certificate's
  SHA-256 so people can check it.

If you decide to attach one, create the key yourself, offline, and keep it
and a backup outside this repository:

```bash
keytool -genkeypair -v -keystore ~/keys/recomplog-release.jks \
  -alias recomplog -keyalg RSA -keysize 4096 -validity 10000
```

and sign a clean build of the tag:

```bash
git checkout v0.1.0 && git submodule update --init
./gradlew clean assembleRelease
BT=$ANDROID_HOME/build-tools/35.0.0
$BT/apksigner sign --ks ~/keys/recomplog-release.jks --ks-key-alias recomplog \
  --out recomplog-0.1.0.apk app/build/outputs/apk/release/app-release-unsigned.apk
$BT/apksigner verify --print-certs recomplog-0.1.0.apk   # certificate SHA-256
sha256sum recomplog-0.1.0.apk > recomplog-0.1.0.apk.sha256
```

Switching F-Droid to your signature later (`Binaries` plus
`AllowedAPKSigningKeys`) would force every existing F-Droid user to
uninstall, so treat "F-Droid signs" as permanent.

## Reproducibility

`app/build.gradle.kts` maps the checkout path and `$CARGO_HOME` to fixed
prefixes when building the Rust bridge (`--remap-path-prefix`), because
panic messages otherwise embed the build directory. Two clean clones in
different directories produce byte-identical unsigned APKs. F-Droid signs
the app itself, so this is not required for publishing, but it lets anyone
check that a build matches the tagged source.

Keep these pinned so builds stay comparable: Rust (`rust-toolchain.toml`),
cargo-ndk 4.1.2, NDK `29.0.14206865`, Gradle (wrapper), AGP and Kotlin
(`build.gradle.kts`), JDK 17.
