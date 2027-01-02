import app.katari.gradle.extensions.desktop

plugins {
    alias(katari.plugins.kotlin.multiplatform)
    alias(katari.plugins.compose)
    alias(katari.plugins.spotless)
}

kotlin {
    android {
        namespace = "app.katari.core.platform"
    }
    desktop()

    sourceSets {
        commonMain {
            dependencies {
                // For @PlatformFacility, which the compiler drops, so core/common isn't needed at run time.
                compileOnly(projects.core.common)
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.ui)
                // NetworkConnectivity reports the network as a Flow.
                api(libs.kotlinx.coroutines.core)
                // ExportedPicture hands a picture's bytes over as a Source.
                api(libs.okio)
            }
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}
