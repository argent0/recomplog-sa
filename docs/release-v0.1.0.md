# Recomplog 0.1.0

First public release of Recomplog: an offline Android app for logging meals,
scale readings and sleep, with daily nutrition and body-measurement reports.

## Highlights

- Chat-like logging sessions with a meal / scale / sleep composer, product
  search with unit autofill, and editable entries kept as plain-text RCL.
- Bundled USDA FoodData Central reference foods (English and Spanish) to
  start your own products from.
- Daily macronutrient, extended and micronutrient reports; measurement trends
  and medians.
- Export food and body logs and reports as CSV, TSV or text, or share them.
- English and Spanish (Argentina).

## Privacy

The app requests no permissions and has no network access. Your data stays
in a SQLite database on the device until you export or share it.

## Install

- **F-Droid** (once the app is accepted): search for *Recomplog*.
- **This release:** download `recomplog-0.1.0.apk` below.
  <!-- Keep the line that matches the APK plan chosen in docs/RELEASING.md -->
  It is signed with the project's release key. SHA-256 of the signing
  certificate: `TODO`.

Requires Android 8.0 (API 26) or newer, on arm64-v8a, armeabi-v7a or x86_64.

## Under the hood

- Engine: [recomplog-core](https://github.com/argent0/recomplog-core) at
  `90eea95`, embedded through a Rust JNI bridge.
- Built with Rust 1.98.0, cargo-ndk 4.1.2, NDK 29.0.14206865, Gradle 8.10.2.

## Data sources

- USDA FoodData Central foundation foods: public domain (CC0 1.0).
- Nutrient component codes, names and units: FAO/INFOODS tagnames.

Full licence and attribution details are in `LICENSE` and
`core/NOTICE.md`.
