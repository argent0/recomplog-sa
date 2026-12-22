import org.jlleitschuh.gradle.ktlint.reporter.ReporterType

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("org.jlleitschuh.gradle.ktlint")
}

// Cross-compile rust-bridge (which embeds recomplog-core) with cargo-ndk into
// a jniLibs dir that every variant packages. Needs cargo-ndk on PATH or in
// $CARGO_HOME/bin (default ~/.cargo/bin); the Rust toolchain is pinned by
// rust-toolchain.toml.
val cargoBridgeDir = rootDir.resolve("rust-bridge")
val cargoCoreDir = rootDir.resolve("core")
val cargoNdkJniLibsDir = layout.buildDirectory.dir("cargoNdk/jniLibs")

val cargoNdkBuild by tasks.registering(Exec::class) {
    description = "Cross-compiles rust-bridge for arm64-v8a/armeabi-v7a/x86_64"
    workingDir = cargoBridgeDir
    val outDir = cargoNdkJniLibsDir.get().asFile
    doFirst { outDir.mkdirs() }
    environment("ANDROID_NDK_HOME", android.ndkDirectory.absolutePath)
    // rustup installs into ~/.cargo/bin, which build servers (F-Droid's
    // included) do not always put on PATH for the Gradle step.
    val cargoHome = File(System.getenv("CARGO_HOME") ?: "${System.getProperty("user.home")}/.cargo")
    environment("PATH", "${cargoHome.resolve("bin").absolutePath}${File.pathSeparator}${System.getenv("PATH")}")
    // Reproducible builds: panic messages embed source paths, so map the
    // checkout and the cargo registry to fixed prefixes. Otherwise the .so
    // files differ by build directory and F-Droid cannot match a signed APK.
    environment(
        "CARGO_ENCODED_RUSTFLAGS",
        listOf(
            "--remap-path-prefix=${rootDir.absolutePath}=/recomplog-sa",
            "--remap-path-prefix=${cargoHome.absolutePath}=/cargo",
        ).joinToString("\u001f"),
    )
    commandLine(
        "cargo",
        "ndk",
        "-t",
        "arm64-v8a",
        "-t",
        "armeabi-v7a",
        "-t",
        "x86_64",
        "-o",
        outDir.absolutePath,
        "build",
        "--release",
        "--locked",
    )
    inputs.dir(cargoBridgeDir.resolve("src"))
    inputs.file(cargoBridgeDir.resolve("Cargo.toml"))
    inputs.file(rootDir.resolve("Cargo.toml"))
    inputs.file(rootDir.resolve("Cargo.lock"))
    inputs.dir(cargoCoreDir.resolve("src"))
    inputs.dir(cargoCoreDir.resolve("migrations"))
    inputs.dir(cargoCoreDir.resolve("data"))
    outputs.dir(outDir)
}

tasks
    .matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }
    .configureEach { dependsOn(cargoNdkBuild) }

android {
    namespace = "com.recomplog.chat"
    compileSdk = 35
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "io.github.argent0.recomplog"
        minSdk = 26
        targetSdk = 35
        // Bump both together and tag the commit `v<versionName>`; F-Droid's
        // update check reads them from the tagged build file.
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Only the ABIs cargoNdkBuild produces; otherwise AndroidX's own
        // x86 libraries would advertise an ABI the bridge does not support.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDir(cargoNdkJniLibsDir)
        }
    }

    // No dependency-info block in the APK: it is encrypted with a Google key
    // and F-Droid rejects it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.2")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
}

ktlint {
    version.set("1.3.1")
    android.set(true)
    ignoreFailures.set(false)
    outputToConsole.set(true)
    reporters {
        reporter(ReporterType.PLAIN)
        reporter(ReporterType.CHECKSTYLE)
    }
    filter {
        exclude { it.file.path.contains("${File.separator}build${File.separator}") }
    }
}
