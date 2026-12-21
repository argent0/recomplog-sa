# recomplog

An offline Android app for logging what you eat, your scale readings and
your sleep, with daily nutrition and body-measurement reports.

Each logging session is a chat-like thread: meals, scale readings and sleep
go in through a composer, and the app keeps them as a plain-text **RCL**
document. The embedded engine, [recomplog-core](https://github.com/argent0/recomplog-core),
checks each document and stores it in a SQLite database on the phone.
Nothing leaves the device: the app has no network permission.

- Sessions with a meal / scale / sleep composer, product search with unit
  autofill, and editable bubbles
- Bundled USDA FoodData Central reference foods (English and Spanish) to
  start products from
- Daily macro, extended and micronutrient reports; measurement trends and
  medians; share as text
- Export food and body logs and reports as CSV, TSV or text
- English and Spanish (Argentina)

## Building

Requirements:

- JDK 17
- Android SDK with platform 35 and NDK `29.0.14206865`
- [rustup](https://rustup.rs); `rust-toolchain.toml` pins the Rust version
  and the Android targets
- cargo-ndk 4.1.2: `cargo install cargo-ndk --version 4.1.2 --locked`

```bash
git clone --recurse-submodules https://github.com/argent0/recomplog-sa.git
cd recomplog-sa
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release-unsigned.apk
```

The Gradle build runs cargo-ndk to cross-compile `rust-bridge/` (which
embeds the `core/` submodule) for arm64-v8a, armeabi-v7a and x86_64.

Checks:

```bash
./gradlew testDebugUnitTest ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest   # needs a device or emulator
(cd rust-bridge && cargo clippy)
```

## Layout

| Path | What |
|------|------|
| `app/` | Kotlin / Jetpack Compose app (Room drafts, outbox, screens) |
| `rust-bridge/` | JNI cdylib exposing recomplog-core to Kotlin |
| `core/` | recomplog-core, as a git submodule |

## Releases

Bump `versionCode` and `versionName` in `app/build.gradle.kts`, commit, and
tag the commit `v<versionName>`.

## Licence

MIT, see `LICENSE`. Bundled reference data comes from USDA FoodData Central
(CC0) and FAO/INFOODS; see `core/NOTICE.md`.
