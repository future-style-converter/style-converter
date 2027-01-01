// runtimes/compose — the Android runtime style engine, packaged as an AGP
// library module (R3). The harness app (apps/android-harness) consumes it as
// project(":runtime"); the module itself has no settings.gradle — it is
// included from apps/android-harness/settings.gradle.kts via an out-of-tree
// projectDir.
plugins {
    id("com.android.library")
    // org.jetbrains.kotlin.android removed: AGP 9's built-in Kotlin support
    // compiles Kotlin sources itself and errors if the old plugin is applied.
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // Library namespace — the engine deliberately does NOT live under the
    // harness's com.styleconverter.test application id.
    namespace = "com.styleconverter.runtime"
    // compileSdk 37.1 (Android 17, first minor release): kept in lockstep
    // with the harness app, whose Compose 1.13 / Coil 3.7 dependencies
    // require minCompileSdk=37.1. AGP 9 spells a minor release with the
    // release(…) block rather than a plain integer.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
    }
}

// android.kotlinOptions was removed in the AGP 9 / KGP 2.x DSL cleanup;
// the replacement is the Kotlin extension's compilerOptions block.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        // The page's test-app entry points are ordinary code inside this module.
        optIn.add("com.styleconverter.runtime.page.StylePageCaptureApi")
    }
}

// The runtime's conformance/decoder suites read repo-level files OUTSIDE
// this module (schema/conformance goldens, fixtures/ JSON) via repo-root
// discovery at test time. Declare them as test-task inputs so Gradle's
// up-to-date check re-runs the suite when only those files change — the
// converter side learned this the hard way when a wave-8 golden edit rode
// past a cached-green test run straight to CI red. NOTE: this build's
// rootDir is apps/android-harness (out-of-tree include), so the repo root
// is resolved relative to THIS module dir instead.
tasks.withType<Test>().configureEach {
    inputs.dir(projectDir.resolve("../../schema").normalize())
    inputs.dir(projectDir.resolve("../../fixtures").normalize())
    // The page examples shared with the SwiftUI tests (page/StylePageExample).
    inputs.dir(projectDir.resolve("../../tools/titan/fixtures/page-view").normalize())
    // The rows of the sticky arithmetic, shared the same way (layout/position/StickyShiftTest).
    inputs.dir(projectDir.resolve("../../tools/titan/fixtures/sticky-shift").normalize())
    // The corpus tests read the gate run this pointer names (CorpusRun.kt).
    // Without it a moved pointer left the suite up to date, so the census
    // kept reporting the old run's green. runs/ itself stays undeclared
    // (large, local, rewritten by every gate).
    inputs.file(projectDir.resolve("../../tools/titan/corpus-run-of-record.txt").normalize())
}

dependencies {
    // Compose runtime surface used by the per-property Appliers.
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    // IR document decoding (core/ir).
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")

    // Image loading for background-image: url()/data-URI support
    // (background/BackgroundImageRenderer.kt, effects/mask/MaskApplier.kt,
    // content/ContentApplier.kt, core/images/ImageCache.kt). Coil 3
    // (io.coil-kt.coil3 coordinates — wave-8 #36 migration): coil-compose
    // carries AsyncImage/rememberAsyncImagePainter; the network fetcher
    // moved to a separate artifact in 3.x and self-registers via
    // ServiceLoader, so http(s) URLs keep loading without loader changes.
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.7.0")

    // Extractor/registry unit tests are plain JVM JUnit4.
    testImplementation("junit:junit:4.13.2")
}
