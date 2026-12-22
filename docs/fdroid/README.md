# F-Droid submission notes

`io.github.argent0.recomplog.yml` is the draft for
`metadata/io.github.argent0.recomplog.yml` in
[fdroiddata](https://gitlab.com/fdroid/fdroiddata). `fdroid lint` and
`fdroid rewritemeta` (fdroidserver 2.4.6, with fdroiddata's
`config/categories.yml`) accept it unchanged.

## What the build does

- `sudo`: installs `build-essential`. Rust build scripts (rusqlite's bundled
  SQLite, for example) link host-side helpers with the system C toolchain.
- `prebuild`: installs rustup with Rust 1.98.0, the three Android targets,
  and cargo-ndk 4.1.2. `rust-toolchain.toml` pins the same version, so
  rustup also picks it up from the checkout.
- `gradle: yes`: F-Droid's own Gradle runs `assembleRelease`. The
  `cargoNdkBuild` task adds `$CARGO_HOME/bin` (default `~/.cargo/bin`) to
  PATH itself, so the build step needs no shell setup.
- `submodules: true` fetches `core/` (recomplog-core, MIT).
- Crates come from crates.io under `--locked`; `deny.toml` limits their
  licences to ones F-Droid accepts (`cargo deny check licenses sources bans`
  passes).

## What the scanner does with this tree

Run with fdroidserver 2.4.6's `scanner.scan_source` on a clean clone:
**0 problems.**

- `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat`: removed by
  the scanner, as for every app; F-Droid uses its own Gradle at the version
  named in `gradle-wrapper.properties` (8.10.2). The committed jar is the
  official 8.10.2 wrapper (SHA-256 `2db75c40…48046`), and the distribution
  checksum is pinned, so the wrapper also passes Gradle's own validation.
- `core/data/**/*.json`: text, not flagged. They are compiled into the
  library with `include_str!`; licences are in `core/NOTICE.md`
  (USDA FDC: CC0; INFOODS: codes, names and units only).
- `fastlane/metadata/android/en-US/images/icon.png`: metadata, not scanned
  as a binary. It is rendered from `app/src/main/res/drawable/ic_launcher.xml`.
- No other binaries, jars, AARs, prebuilt `.so` files or proprietary
  dependencies (no Firebase / Play Services). The APK requests no
  permissions.

## Anti-features

None expected: no network access, no tracking, no ads, no non-free
dependencies or assets.

## Reproducible builds / signature

Two clean clones in different directories build byte-identical unsigned
APKs (see `docs/RELEASING.md`; checked on one machine, so the first real F-Droid build is the true test). Once you publish a signed APK on GitHub,
you can add `Binaries` and `AllowedAPKSigningKeys` to the recipe so F-Droid
ships your signature; that has to be decided before the first merge request
is merged.

## Submitting (needs the public repo and the `v0.1.0` tag first)

1. Fork https://gitlab.com/fdroid/fdroiddata and create a branch named
   `io.github.argent0.recomplog`.
2. Copy this file to `metadata/io.github.argent0.recomplog.yml`.
3. Run `fdroid lint` / `fdroid rewritemeta` and, ideally,
   `fdroid build -v -l io.github.argent0.recomplog` in the fdroiddata
   container.
4. Open the merge request with the "App inclusion" template.
